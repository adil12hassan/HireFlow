package tech.arqyon.hireflow.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyService;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.JobDtos.JobPageResponse;
import tech.arqyon.hireflow.jobs.JobDtos.JobResponse;

class JobServiceTest {

    private final JobRepository jobs = mock(JobRepository.class);
    private final JobQuestionRepository questions =
        mock(JobQuestionRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final CompanyService companies = mock(CompanyService.class);
    private final JobService service =
        new JobService(jobs, questions, profiles, companies);

    private final UUID posterId = UUID.randomUUID();
    private final UUID jobId = UUID.randomUUID();

    private Job draftJob() throws Exception {
        Job job = new Job(posterId, null, "Backend Engineer",
            "Build HireFlow.", "remote", "full_time");
        Field id = Job.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(job, jobId);
        return job;
    }

    @Test
    void publishSetsExpiryAndLastReviewed() throws Exception {
        Job job = draftJob();
        when(profiles.existsById(posterId)).thenReturn(true);
        when(jobs.findById(jobId)).thenReturn(Optional.of(job));
        when(jobs.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

        Instant before = Instant.now();
        JobResponse response = service.publish(posterId, jobId);

        assertThat(response.status()).isEqualTo("open");
        assertThat(response.publishedAt()).isAfterOrEqualTo(before);
        assertThat(response.lastReviewedAt()).isAfterOrEqualTo(before);
        assertThat(response.expiresAt())
            .isAfter(before.plusSeconds(29L * 24 * 3600));
    }

    @Test
    void publishingOpenJobIsInvalidTransition() throws Exception {
        Job job = draftJob();
        job.setStatus("open");
        when(profiles.existsById(posterId)).thenReturn(true);
        when(jobs.findById(jobId)).thenReturn(Optional.of(job));

        assertThatThrownBy(() -> service.publish(posterId, jobId))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("invalid_transition");
            });
    }

    @Test
    void salaryValidationRejectsInvertedAndCurrencyless() {
        assertThatThrownBy(() -> JobService.checkSalary(200, 100, "PKR"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("invalid_salary"));
        assertThatThrownBy(() -> JobService.checkSalary(100, null, null))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("invalid_salary"));
        JobService.checkSalary(100, 200, "PKR");
        JobService.checkSalary(null, null, null);
    }

    @Test
    void publicSearchCapsPageSizeAndUsesOpenOnlyQuery() {
        when(jobs.searchPublic(any(Instant.class), eq("java"), isNull(),
                eq("remote"), isNull(), isNull(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        JobPageResponse response = service.searchPublic(
            "java", null, "remote", null, null, 0, 500);

        assertThat(response.size()).isEqualTo(50);
        assertThat(response.items()).isEmpty();
        verify(jobs).searchPublic(any(Instant.class), eq("java"), isNull(),
            eq("remote"), isNull(), isNull(), any(Pageable.class));
    }
}
