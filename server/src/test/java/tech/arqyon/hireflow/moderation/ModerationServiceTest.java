package tech.arqyon.hireflow.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyRepository;
import tech.arqyon.hireflow.content.CommentRepository;
import tech.arqyon.hireflow.content.Post;
import tech.arqyon.hireflow.content.PostRepository;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.JobRepository;
import tech.arqyon.hireflow.messaging.MessageRepository;
import tech.arqyon.hireflow.moderation.ModerationDtos.ModerationActionRequest;
import tech.arqyon.hireflow.network.Report;
import tech.arqyon.hireflow.network.ReportRepository;
import tech.arqyon.hireflow.notifications.NotificationService;

class ModerationServiceTest {

    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final ReportRepository reports =
        mock(ReportRepository.class);
    private final PostRepository posts = mock(PostRepository.class);
    private final CommentRepository comments =
        mock(CommentRepository.class);
    private final MessageRepository messages =
        mock(MessageRepository.class);
    private final JobRepository jobs = mock(JobRepository.class);
    private final CompanyRepository companies =
        mock(CompanyRepository.class);
    private final ModerationActionRepository actions =
        mock(ModerationActionRepository.class);
    private final AuditLogRepository audit =
        mock(AuditLogRepository.class);
    private final NotificationService notifications =
        mock(NotificationService.class);
    private final ModerationService service = new ModerationService(
        profiles, reports, posts, comments, messages, jobs,
        companies, actions, audit, notifications);

    private final UUID staffId = UUID.randomUUID();
    private final UUID authorId = UUID.randomUUID();

    private Profile staff() {
        Profile profile = new Profile(staffId, "staff-one", "Staff");
        profile.setStaff(true);
        return profile;
    }

    @Test
    void nonStaffGets404() {
        Profile normal = new Profile(staffId, "normal-one", "Normal");
        when(profiles.findById(staffId)).thenReturn(Optional.of(normal));

        assertThatThrownBy(() -> service.listReports(staffId, "open",
            0, 20)).isInstanceOf(ApiException.class);
        verify(reports, never())
            .findByStatusOrderByCreatedAtDesc(any(), any());
    }

    @Test
    void removeContentSoftDeletesPostAndRecordsEverything() {
        UUID postId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        Report report = new Report(UUID.randomUUID(), "post", postId,
            "spam", null);
        Post post = new Post(authorId, null, "spam post",
            "public", true);
        when(profiles.findById(staffId))
            .thenReturn(Optional.of(staff()));
        when(reports.findById(reportId)).thenReturn(Optional.of(report));
        when(posts.findById(postId)).thenReturn(Optional.of(post));

        var response = service.act(staffId, reportId,
            new ModerationActionRequest("remove_content", "spam"));

        assertThat(post.getDeletedAt()).isNotNull();
        assertThat(report.getStatus()).isEqualTo("actioned");
        assertThat(report.getResolvedAt()).isNotNull();
        assertThat(response.action()).isEqualTo("remove_content");
        verify(actions).save(any(ModerationAction.class));
        verify(audit).save(any(AuditLog.class));
    }

    @Test
    void suspendSetsAccountStatusAndNotifies() {
        UUID reportId = UUID.randomUUID();
        Report report = new Report(UUID.randomUUID(), "profile",
            authorId, "harassment", null);
        Profile author = new Profile(authorId, "author-one", "Author");
        when(profiles.findById(staffId))
            .thenReturn(Optional.of(staff()));
        when(profiles.findById(authorId))
            .thenReturn(Optional.of(author));
        when(reports.findById(reportId)).thenReturn(Optional.of(report));

        service.act(staffId, reportId,
            new ModerationActionRequest("suspend", "repeated abuse"));

        assertThat(author.getAccountStatus()).isEqualTo("suspended");
        verify(notifications).notify(eq(authorId), eq("security"),
            eq(staffId), eq("report"), any());
    }
}
