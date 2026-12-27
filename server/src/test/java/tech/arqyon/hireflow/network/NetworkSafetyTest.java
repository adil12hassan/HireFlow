package tech.arqyon.hireflow.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyRepository;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.JobRepository;
import tech.arqyon.hireflow.network.NetworkDtos.CreateReportRequest;
import tech.arqyon.hireflow.network.NetworkDtos.FollowRequest;

class NetworkSafetyTest {

    private final UUID me = UUID.randomUUID();
    private final UUID them = UUID.randomUUID();

    private Profile profile(UUID id) {
        return new Profile(id, "member-" + id.toString().substring(0, 8),
            "Test Member");
    }

    @Test
    void blockRemovesConnectionAndFollows() {
        BlockRepository blocks = mock(BlockRepository.class);
        ConnectionRepository connections =
            mock(ConnectionRepository.class);
        FollowService follows = mock(FollowService.class);
        ProfileRepository profiles = mock(ProfileRepository.class);
        BlockService service =
            new BlockService(blocks, connections, follows, profiles);

        Connection accepted = new Connection(me, them, null);
        accepted.setStatus("accepted");
        when(profiles.existsById(me)).thenReturn(true);
        when(profiles.findById(them)).thenReturn(Optional.of(profile(them)));
        when(blocks.existsByIdBlockerIdAndIdBlockedId(me, them))
            .thenReturn(false);
        when(connections.findPair(me, them))
            .thenReturn(Optional.of(accepted));

        BlockService.BlockResult result = service.block(me, them);

        assertThat(result.created()).isTrue();
        assertThat(result.block().blocked()).isTrue();
        assertThat(accepted.getStatus()).isEqualTo("removed");
        assertThat(accepted.getRespondedAt()).isNotNull();
        verify(blocks).save(any(Block.class));
        verify(connections).save(accepted);
        verify(follows).deleteBetweenProfiles(me, them);
    }

    @Test
    void followRequiresExactlyOneTarget() {
        FollowService service = new FollowService(
            mock(JdbcTemplate.class), mock(BlockRepository.class),
            mock(ProfileRepository.class), mock(CompanyRepository.class),
            mock(tech.arqyon.hireflow.notifications
                .NotificationService.class));

        assertThatThrownBy(() -> service.follow(me,
                new FollowRequest(null, null)))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(api.code()).isEqualTo("invalid_target");
            });
        assertThatThrownBy(() -> service.follow(me,
                new FollowRequest(them, UUID.randomUUID())))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("invalid_target"));
        assertThatThrownBy(() -> service.follow(me,
                new FollowRequest(me, null)))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("self_follow"));
    }

    @Test
    void duplicateOpenReportIsConflict() {
        ReportRepository reports = mock(ReportRepository.class);
        ProfileRepository profiles = mock(ProfileRepository.class);
        ReportService service = new ReportService(reports, profiles,
            mock(CompanyRepository.class), mock(JobRepository.class),
            mock(JdbcTemplate.class));

        when(profiles.existsById(me)).thenReturn(true);
        when(profiles.findById(them)).thenReturn(Optional.of(profile(them)));
        when(reports
            .existsByReporterIdAndTargetTypeAndTargetIdAndStatusIn(
                eq(me), eq("profile"), eq(them), anyList()))
            .thenReturn(true);

        assertThatThrownBy(() -> service.create(me,
                new CreateReportRequest("profile", them, "spam", null)))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.CONFLICT);
                assertThat(api.code()).isEqualTo("already_reported");
            });
    }

    @Test
    void reportOnMissingPostIsNotFound() {
        ReportRepository reports = mock(ReportRepository.class);
        ProfileRepository profiles = mock(ProfileRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ReportService service = new ReportService(reports, profiles,
            mock(CompanyRepository.class), mock(JobRepository.class), jdbc);
        UUID postId = UUID.randomUUID();

        when(profiles.existsById(me)).thenReturn(true);
        when(jdbc.queryForObject(any(String.class), eq(Long.class),
            eq(postId))).thenReturn(0L);

        assertThatThrownBy(() -> service.create(me,
                new CreateReportRequest("post", postId, "spam",
                    "details")))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).status())
                .isEqualTo(HttpStatus.NOT_FOUND));
    }
}
