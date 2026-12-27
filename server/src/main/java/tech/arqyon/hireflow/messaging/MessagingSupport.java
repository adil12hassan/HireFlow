package tech.arqyon.hireflow.messaging;

import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.ConnectionRepository;

/** Shared checks for messaging services. */
final class MessagingSupport {

    private MessagingSupport() {
    }

    static void requireProfile(ProfileRepository profiles, UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }

    static Profile requireTargetProfile(ProfileRepository profiles,
                                        UUID profileId) {
        return profiles.findById(profileId)
            .filter(profile -> profile.getDeletedAt() == null)
            .orElseThrow(() -> ApiException.notFound("Profile"));
    }

    static PageRequest page(int page, int size) {
        return PageRequest.of(Math.max(page, 0),
            Math.min(Math.max(size, 1), 50));
    }

    /** Sorted pair key: one direct thread per pair, either direction. */
    static String directKey(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
    }

    static boolean isConnected(ConnectionRepository connections,
                               UUID a, UUID b) {
        return connections.findPair(a, b)
            .map(pair -> "accepted".equals(pair.getStatus()))
            .orElse(false);
    }

    /** Non-members get 404 so conversation existence does not leak. */
    static ConversationMember requireMember(
            ConversationMemberRepository members, UUID conversationId,
            UUID userId) {
        return members
            .findByIdConversationIdAndIdProfileId(conversationId, userId)
            .orElseThrow(() -> ApiException.notFound("Conversation"));
    }
}
