package tech.arqyon.hireflow.notifications;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tech.arqyon.hireflow.identity.Profile;
import tools.jackson.databind.JsonNode;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record PageResponse<T>(List<T> items, int page, int size,
                                  long total) {
    }

    public record ProfileSummary(UUID id, String slug, String fullName,
                                 String headline, String avatarPath) {

        static ProfileSummary from(Profile p) {
            return p == null ? null : new ProfileSummary(p.getId(),
                p.getSlug(), p.getFullName(), p.getHeadline(),
                p.getAvatarPath());
        }
    }

    public record NotificationResponse(
            UUID id, String type, ProfileSummary actor,
            String targetType, UUID targetId, int actorCount,
            Instant readAt, Instant createdAt, Instant updatedAt) {

        static NotificationResponse from(Notification n, Profile actor) {
            return new NotificationResponse(n.getId(), n.getType(),
                ProfileSummary.from(actor), n.getTargetType(),
                n.getTargetId(), n.getActorCount(), n.getReadAt(),
                n.getCreatedAt(), n.getUpdatedAt());
        }
    }

    public record UnreadCountResponse(long count) {
    }

    public record PrefEntry(
            @NotBlank String type,
            @NotBlank
            @Pattern(regexp = "in_app|email|push") String channel,
            boolean enabled) {
    }

    public record PrefsResponse(List<PrefEntry> prefs) {
    }

    public record UpdatePrefsRequest(
            @NotNull @Size(max = 39) List<@Valid PrefEntry> prefs) {
    }

    public record DeviceTokenRequest(
            @NotBlank
            @Pattern(regexp = "android|ios|web") String platform,
            @NotBlank @Size(max = 1024) String token) {
    }

    public record DeleteDeviceTokenRequest(
            @NotBlank @Size(max = 1024) String token) {
    }

    /** Token value is deliberately never echoed back. */
    public record DeviceTokenResponse(String platform,
                                      Instant lastSeenAt) {
    }

    public record JobAlertRequest(
            @NotNull JsonNode query,
            @NotBlank
            @Pattern(regexp = "daily|weekly") String frequency,
            @Size(max = 3)
            List<@Pattern(regexp = "in_app|email|push") String> channels) {
    }

    public record JobAlertResponse(
            UUID id, JsonNode query, String frequency,
            List<String> channels, Instant lastRunAt,
            Instant createdAt) {
    }
}
