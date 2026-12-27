package tech.arqyon.hireflow.network;

import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;

/** Shared checks for network services. */
final class NetworkSupport {

    private NetworkSupport() {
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

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
