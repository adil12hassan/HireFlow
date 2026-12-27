package tech.arqyon.hireflow.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.ApplicationDtos.ApplicationResponse;
import tech.arqyon.hireflow.jobs.ApplicationDtos.ApplyRequest;
import tech.arqyon.hireflow.jobs.ApplicationDtos.StatusRequest;

class ApplicationServiceTest {

    private final ApplicationRepository applications =
        mock(ApplicationRepository.class);
    private final ApplicationAnswerRepository answers =
        mock(ApplicationAnswerRepository.class);
    private final ApplicationEventRepository events =
        mock(ApplicationEventRepository.class);
    private final JobQuestionRepository questions =
        mock(JobQuestionRepository.class);
    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final JobService jobService = mock(JobService.class);
    private final ApplicationService service = new ApplicationService(
        applications, answers, events, questions, resumes, profiles,
        jobService,
        org.mockito.Mockito.mock(
            tech.arqyon.hireflow.notifications.NotificationService.class));

    private final UUID posterId = UUID.randomUUID();
    private final UUID applicantId = UUID.randomUUID();
    private final UUID jobId = UUID.randomUUID();
    private final UUID applicationId = UUID.randomUUID();

    private Job openJob() throws Exception {
        Job job = new Job(posterId, null, "Backend Engineer",
            "Build HireFlow.", "remote", "full_time");
        Field id = Job.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(job, jobId);
        job.setStatus("open");
        job.setPublishedAt(Instant.now());
        job.setExpiresAt(Instant.now().plusSeconds(86400));
        return job;
    }

    private Application application(String status) throws Exception {
        Application application =
            new Application(jobId, applicantId, null, null);
        Field id = Application.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(application, applicationId);
        application.setStatus(status);
        return application;
    }

    @Test
    void applyingToOwnJobIsRejected() throws Exception {
        when(profiles.existsById(posterId)).thenReturn(true);
        when(jobService.requireJob(jobId)).thenReturn(openJob());

        assertThatThrownBy(() -> service.apply(posterId, jobId,
                new ApplyRequest(null, null, List.of())))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(api.code()).isEqualTo("own_job");
            });
    }

    @Test
    void duplicateApplicationConflicts() throws Exception {
        when(profiles.existsById(applicantId)).thenReturn(true);
        when(jobService.requireJob(jobId)).thenReturn(openJob());
        when(applications.existsByJobIdAndApplicantId(jobId, applicantId))
            .thenReturn(true);

        assertThatThrownBy(() -> service.apply(applicantId, jobId,
                new ApplyRequest(null, null, List.of())))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("already_applied");
            });
    }

    @Test
    void invalidStatusTransitionConflicts() throws Exception {
        Application application = application("submitted");
        Job job = openJob();
        when(profiles.existsById(posterId)).thenReturn(true);
        when(applications.findById(applicationId))
            .thenReturn(Optional.of(application));
        when(jobService.requireJob(jobId)).thenReturn(job);
        when(jobService.canManage(posterId, job)).thenReturn(true);

        assertThatThrownBy(() -> service.changeStatus(posterId,
                applicationId, new StatusRequest("hired", null)))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("invalid_transition");
            });
    }

    @Test
    void validTransitionAppendsEvent() throws Exception {
        Application application = application("submitted");
        Job job = openJob();
        when(profiles.existsById(posterId)).thenReturn(true);
        when(applications.findById(applicationId))
            .thenReturn(Optional.of(application));
        when(jobService.requireJob(jobId)).thenReturn(job);
        when(jobService.canManage(posterId, job)).thenReturn(true);
        when(applications.save(any(Application.class)))
            .thenAnswer(inv -> inv.getArgument(0));
        when(answers.findByIdApplicationIdIn(any())).thenReturn(List.of());
        when(events.findByApplicationIdInOrderByCreatedAtAsc(any()))
            .thenReturn(List.of());

        ApplicationResponse response = service.changeStatus(posterId,
            applicationId, new StatusRequest("shortlisted", "strong"));

        assertThat(response.status()).isEqualTo("shortlisted");
        ArgumentCaptor<ApplicationEvent> captor =
            ArgumentCaptor.forClass(ApplicationEvent.class);
        verify(events).save(captor.capture());
        assertThat(captor.getValue().getFromStatus())
            .isEqualTo("submitted");
        assertThat(captor.getValue().getToStatus())
            .isEqualTo("shortlisted");
        assertThat(captor.getValue().getActorId()).isEqualTo(posterId);
    }
}
