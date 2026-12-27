package tech.arqyon.hireflow.network;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tech.arqyon.hireflow.company.Company;
import tech.arqyon.hireflow.identity.Profile;

public final class NetworkDtos {

    private NetworkDtos() {
    }

    public record PageResponse<T>(List<T> items, int page, int size,
                                  long total) {
    }

    public record ProfileSummary(UUID id, String slug, String fullName,
                                 String headline, String avatarPath) {

        static ProfileSummary from(Profile p) {
            return new ProfileSummary(p.getId(), p.getSlug(),
                p.getFullName(), p.getHeadline(), p.getAvatarPath());
        }
    }

    public record CompanySummary(UUID id, String slug, String name,
                                 String logoPath) {

        static CompanySummary from(Company c) {
            return new CompanySummary(c.getId(), c.getSlug(), c.getName(),
                c.getLogoPath());
        }
    }

    public record CreateConnectionRequest(
            @NotNull UUID addresseeId,
            @Size(max = 300) String note) {
    }

    public record ConnectionResponse(
            UUID id, String status, String note, UUID requesterId,
            UUID addresseeId, ProfileSummary otherProfile,
            Instant createdAt, Instant respondedAt) {

        static ConnectionResponse from(Connection c, Profile other) {
            return new ConnectionResponse(c.getId(), c.getStatus(),
                c.getNote(), c.getRequesterId(), c.getAddresseeId(),
                other == null ? null : ProfileSummary.from(other),
                c.getCreatedAt(), c.getRespondedAt());
        }
    }

    public record RelationshipResponse(String status) {
    }

    public record FollowRequest(UUID targetProfileId, UUID targetCompanyId) {
    }

    public record FollowResponse(ProfileSummary profile,
                                 CompanySummary company,
                                 Instant createdAt) {
    }

    public record MyFollowsResponse(List<ProfileSummary> profiles,
                                    List<CompanySummary> companies) {
    }

    public record FollowerCountResponse(long count) {
    }

    public record BlockResponse(UUID profileId, boolean blocked) {
    }

    public record CreateReportRequest(
            @NotBlank
            @Pattern(regexp = "profile|post|comment|job|company|message")
            String targetType,
            @NotNull UUID targetId,
            @NotBlank
            @Pattern(regexp =
                "spam|harassment|fake_profile|fake_job|scam|inappropriate|other")
            String reason,
            @Size(max = 1000) String details) {
    }

    public record ReportResponse(
            UUID id, String targetType, UUID targetId, String reason,
            String details, String status, Instant createdAt,
            Instant resolvedAt) {

        static ReportResponse from(Report r) {
            return new ReportResponse(r.getId(), r.getTargetType(),
                r.getTargetId(), r.getReason(), r.getDetails(),
                r.getStatus(), r.getCreatedAt(), r.getResolvedAt());
        }
    }
}
