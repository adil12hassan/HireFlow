package tech.arqyon.hireflow.notifications;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.notifications.NotificationDtos.DeviceTokenRequest;
import tech.arqyon.hireflow.notifications.NotificationDtos.DeviceTokenResponse;

/**
 * Push device tokens. Upsert is by token value: the same physical
 * device signing in as another profile reassigns the token. Token
 * values are never logged or returned.
 */
@Service
public class DeviceTokenService {

    private final DeviceTokenRepository tokens;
    private final ProfileRepository profiles;

    public DeviceTokenService(DeviceTokenRepository tokens,
                              ProfileRepository profiles) {
        this.tokens = tokens;
        this.profiles = profiles;
    }

    @Transactional
    public DeviceTokenResponse register(UUID userId,
                                        DeviceTokenRequest request) {
        requireProfile(userId);
        DeviceToken saved = tokens.findByToken(request.token())
            .map(existing -> {
                existing.reassign(userId, request.platform());
                return tokens.save(existing);
            })
            .orElseGet(() -> tokens.save(new DeviceToken(userId,
                request.platform(), request.token())));
        return new DeviceTokenResponse(saved.getPlatform(),
            saved.getLastSeenAt());
    }

    /** Own tokens only; unknown or someone else's token is a no-op. */
    @Transactional
    public void unregister(UUID userId, String token) {
        requireProfile(userId);
        tokens.findByToken(token)
            .filter(existing -> existing.getProfileId().equals(userId))
            .ifPresent(tokens::delete);
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }
}
