package tech.arqyon.hireflow.moderation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.network.Report;

public final class ModerationDtos {

    private ModerationDtos() {
    }

    public record PageResponse<T>(List<T> items, int page, int size,
                                  long total) {
    }

    public record ProfileSummary(UUID id, String slug, String fullName,
                                 String headline, String avatarPath,
                                 String accountStatus) {

        static ProfileSummary from(Profile p) {
            return p == null ? null : new ProfileSummary(p.getId(),
                p.getSlug(), p.getFullName(), p.getHeadline(),
                p.getAvatarPath(), p.getAccountStatus());
        }
    }

    public record TargetSummary(String type, UUID id, String label) {
    }

    public record ModerationReportResponse(
            UUID id, ProfileSummary reporter, TargetSummary target,
            String reason, String details, String status,
            Instant createdAt, Instant resolvedAt) {

        static ModerationReportResponse from(Report report,
                                             Profile reporter,
                                             String targetLabel) {
            return new ModerationReportResponse(report.getId(),
                ProfileSummary.from(reporter),
                new TargetSummary(report.getTargetType(),
                    report.getTargetId(), targetLabel),
                report.getReason(), report.getDetails(),
                report.getStatus(), report.getCreatedAt(),
                report.getResolvedAt());
        }
    }

    public record ModerationActionRequest(
            @NotBlank
            @Pattern(regexp = "warn|remove_content|restrict|suspend"
                + "|restore|dismiss_report")
            String action,
            @Size(max = 1000) String reason) {
    }

    public record ModerationActionResponse(
            ModerationReportResponse report, String action) {
    }
}
