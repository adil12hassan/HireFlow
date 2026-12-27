package tech.arqyon.hireflow.notifications;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.notifications.NotificationDtos.NotificationResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.PageResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.PrefEntry;
import tech.arqyon.hireflow.notifications.NotificationDtos.PrefsResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.UnreadCountResponse;
import tech.arqyon.hireflow.notifications.NotificationDtos.UpdatePrefsRequest;

/**
 * Notifications with grouping and per-channel preferences.
 *
 * Defaults are conservative: in-app for every type, email only for
 * application updates, security and job alerts, push only for
 * messages, message requests, connection requests and application
 * updates. Email/push delivery itself is the outbox worker in the
 * next section; here enabled channels only write outbox rows whose
 * payload holds ids, never message bodies or tokens.
 */
@Service
public class NotificationService {

    static final List<String> TYPES = List.of(
        "connection_request", "connection_accepted", "follow",
        "reaction", "comment", "mention", "message",
        "message_request", "job_alert", "application_update",
        "application_received", "company_activity", "security");

    static final List<String> CHANNELS =
        List.of("in_app", "email", "push");

    private static final Set<String> EMAIL_DEFAULT_ON = Set.of(
        "application_update", "security", "job_alert");

    private static final Set<String> PUSH_DEFAULT_ON = Set.of(
        "message", "message_request", "connection_request",
        "application_update");

    private final NotificationRepository notifications;
    private final NotificationPrefRepository prefs;
    private final OutboxRepository outbox;
    private final ProfileRepository profiles;

    public NotificationService(NotificationRepository notifications,
                               NotificationPrefRepository prefs,
                               OutboxRepository outbox,
                               ProfileRepository profiles) {
        this.notifications = notifications;
        this.prefs = prefs;
        this.outbox = outbox;
        this.profiles = profiles;
    }

    /**
     * Record one event for one recipient. Self-notifications are
     * skipped. Unread rows group on type + target, so repeat events
     * bump actor_count instead of stacking rows.
     */
    @Transactional
    public void notify(UUID recipientId, String type, UUID actorId,
                       String targetType, UUID targetId) {
        if (recipientId == null || recipientId.equals(actorId)) {
            return;
        }
        Map<String, Boolean> enabled = enabledChannels(recipientId, type);
        if (enabled.get("in_app")) {
            String groupKey = type + ":" + targetType + ":" + targetId;
            notifications
                .findFirstByRecipientIdAndGroupKeyAndReadAtIsNull(
                    recipientId, groupKey)
                .ifPresentOrElse(existing -> {
                    existing.addActor(actorId);
                    notifications.save(existing);
                }, () -> notifications.save(new Notification(
                    recipientId, type, actorId, targetType, targetId,
                    groupKey)));
        }
        if (enabled.get("email")) {
            outbox.save(new Outbox("notification.email",
                payload(recipientId, type, actorId, targetType, targetId)));
        }
        if (enabled.get("push")) {
            outbox.save(new Outbox("notification.push",
                payload(recipientId, type, actorId, targetType, targetId)));
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> myNotifications(
            UUID userId, int page, int size) {
        requireProfile(userId);
        Page<Notification> result = notifications
            .findByRecipientIdOrderByUpdatedAtDesc(userId,
                pageRequest(page, size));
        Map<UUID, Profile> actors = new HashMap<>();
        profiles.findAllById(result.getContent().stream()
                .map(Notification::getActorId)
                .filter(id -> id != null)
                .collect(Collectors.toSet()))
            .forEach(p -> actors.put(p.getId(), p));
        return new PageResponse<>(result.getContent().stream()
            .map(n -> NotificationResponse.from(n,
                actors.get(n.getActorId()))).toList(),
            result.getNumber(), result.getSize(),
            result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(UUID userId) {
        requireProfile(userId);
        return new UnreadCountResponse(
            notifications.countByRecipientIdAndReadAtIsNull(userId));
    }

    @Transactional
    public NotificationResponse markRead(UUID userId,
                                         UUID notificationId) {
        requireProfile(userId);
        Notification notification = notifications.findById(notificationId)
            .filter(n -> n.getRecipientId().equals(userId))
            .orElseThrow(() -> ApiException.notFound("Notification"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notifications.save(notification);
        }
        Profile actor = notification.getActorId() == null ? null
            : profiles.findById(notification.getActorId()).orElse(null);
        return NotificationResponse.from(notification, actor);
    }

    @Transactional
    public UnreadCountResponse markAllRead(UUID userId) {
        requireProfile(userId);
        notifications.markAllRead(userId, Instant.now());
        return new UnreadCountResponse(0);
    }

    /** Full type x channel matrix, defaults filled in. */
    @Transactional(readOnly = true)
    public PrefsResponse myPrefs(UUID userId) {
        requireProfile(userId);
        Map<String, Boolean> overrides = new HashMap<>();
        prefs.findByIdProfileId(userId).forEach(pref -> overrides.put(
            pref.getId().getType() + ":" + pref.getId().getChannel(),
            pref.isEnabled()));
        List<PrefEntry> matrix = new ArrayList<>();
        for (String type : TYPES) {
            for (String channel : CHANNELS) {
                matrix.add(new PrefEntry(type, channel, overrides
                    .getOrDefault(type + ":" + channel,
                        defaultEnabled(type, channel))));
            }
        }
        return new PrefsResponse(matrix);
    }

    /** Replace the provided entries; unlisted ones keep their value. */
    @Transactional
    public PrefsResponse updatePrefs(UUID userId,
                                     UpdatePrefsRequest request) {
        requireProfile(userId);
        for (PrefEntry entry : request.prefs()) {
            if (!TYPES.contains(entry.type())
                    || !CHANNELS.contains(entry.channel())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                    "invalid_pref",
                    "Unknown notification type or channel.");
            }
            prefs.save(new NotificationPref(userId, entry.type(),
                entry.channel(), entry.enabled()));
        }
        return myPrefs(userId);
    }

    static boolean defaultEnabled(String type, String channel) {
        return switch (channel) {
            case "in_app" -> true;
            case "email" -> EMAIL_DEFAULT_ON.contains(type);
            case "push" -> PUSH_DEFAULT_ON.contains(type);
            default -> false;
        };
    }

    private Map<String, Boolean> enabledChannels(UUID recipientId,
                                                 String type) {
        Map<String, Boolean> enabled = new HashMap<>();
        for (String channel : CHANNELS) {
            enabled.put(channel, defaultEnabled(type, channel));
        }
        prefs.findByIdProfileIdAndIdType(recipientId, type)
            .forEach(pref -> enabled.put(pref.getId().getChannel(),
                pref.isEnabled()));
        return enabled;
    }

    /** Ids only. No message body, no token, no email address. */
    private String payload(UUID recipientId, String type, UUID actorId,
                           String targetType, UUID targetId) {
        return "{\"recipientId\":\"" + recipientId
            + "\",\"type\":\"" + type
            + "\",\"actorId\":" + quoted(actorId)
            + ",\"targetType\":" + quoted(targetType)
            + ",\"targetId\":" + quoted(targetId) + "}";
    }

    private String quoted(Object value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }

    private PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(page, 0),
            Math.min(Math.max(size, 1), 50));
    }
}
