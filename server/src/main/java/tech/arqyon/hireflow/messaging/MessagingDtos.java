package tech.arqyon.hireflow.messaging;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tech.arqyon.hireflow.identity.Profile;

public final class MessagingDtos {

    private MessagingDtos() {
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

    public record DirectConversationRequest(
            @NotNull UUID profileId,
            @Size(max = 8000) String body,
            UUID clientId) {
    }

    public record GroupConversationRequest(
            @NotNull @Size(min = 2, max = 20) List<UUID> memberIds,
            @Size(max = 8000) String body,
            UUID clientId) {
    }

    public record SendMessageRequest(
            @NotBlank @Size(max = 8000) String body,
            @NotNull UUID clientId) {
    }

    public record MuteRequest(@NotNull Boolean muted) {
    }

    public record MessageResponse(
            UUID id, UUID conversationId, ProfileSummary sender,
            String body, boolean deleted, UUID clientId,
            Instant createdAt) {

        static MessageResponse from(Message message, Profile sender) {
            boolean deleted = message.getDeletedAt() != null;
            return new MessageResponse(message.getId(),
                message.getConversationId(),
                ProfileSummary.from(sender),
                deleted ? null : message.getBody(),
                deleted, message.getClientId(),
                message.getCreatedAt());
        }
    }

    public record ConversationResponse(
            UUID id, boolean group, String state, boolean muted,
            List<ProfileSummary> members, MessageResponse lastMessage,
            long unreadCount, Instant lastMessageAt,
            Instant createdAt) {
    }
}
