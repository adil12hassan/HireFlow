package tech.arqyon.hireflow.notifications;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.notifications.NotificationDtos.DeleteDeviceTokenRequest;
import tech.arqyon.hireflow.notifications.NotificationDtos.DeviceTokenRequest;
import tech.arqyon.hireflow.notifications.NotificationDtos.DeviceTokenResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.NotificationResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.PageResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.PrefsResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.UnreadCountResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.UpdatePrefsRequest;

/** Notifications, preferences and device tokens. JWT subject only. */
@RestController
public class NotificationController {

    private final NotificationService notifications;
    private final DeviceTokenService deviceTokens;

    public NotificationController(NotificationService notifications,
                                  DeviceTokenService deviceTokens) {
        this.notifications = notifications;
        this.deviceTokens = deviceTokens;
    }

    @GetMapping("/api/v1/me/notifications")
    PageResponse<NotificationResponse> myNotifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return notifications.myNotifications(userId(jwt), page, size);
    }

    @GetMapping("/api/v1/me/notifications/unread-count")
    UnreadCountResponse unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return notifications.unreadCount(userId(jwt));
    }

    @PostMapping("/api/v1/me/notifications/{id}/read")
    NotificationResponse markRead(@AuthenticationPrincipal Jwt jwt,
                                  @PathVariable UUID id) {
        return notifications.markRead(userId(jwt), id);
    }

    @PostMapping("/api/v1/me/notifications/read-all")
    UnreadCountResponse markAllRead(@AuthenticationPrincipal Jwt jwt) {
        return notifications.markAllRead(userId(jwt));
    }

    @GetMapping("/api/v1/me/notification-prefs")
    PrefsResponse myPrefs(@AuthenticationPrincipal Jwt jwt) {
        return notifications.myPrefs(userId(jwt));
    }

    @PutMapping("/api/v1/me/notification-prefs")
    PrefsResponse updatePrefs(@AuthenticationPrincipal Jwt jwt,
                              @Valid @RequestBody
                              UpdatePrefsRequest request) {
        return notifications.updatePrefs(userId(jwt), request);
    }

    @PostMapping("/api/v1/me/device-tokens")
    DeviceTokenResponse registerToken(@AuthenticationPrincipal Jwt jwt,
                                      @Valid @RequestBody
                                      DeviceTokenRequest request) {
        return deviceTokens.register(userId(jwt), request);
    }

    @DeleteMapping("/api/v1/me/device-tokens")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unregisterToken(@AuthenticationPrincipal Jwt jwt,
                         @Valid @RequestBody
                         DeleteDeviceTokenRequest request) {
        deviceTokens.unregister(userId(jwt), request.token());
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
