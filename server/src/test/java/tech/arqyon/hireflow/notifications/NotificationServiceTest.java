package tech.arqyon.hireflow.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.notifications.NotificationDtos.DeviceTokenRequest;
import tech.arqyon.hireflow.notifications.NotificationDtos.PrefEntry;

class NotificationServiceTest {

    private final NotificationRepository notifications =
        mock(NotificationRepository.class);
    private final NotificationPrefRepository prefs =
        mock(NotificationPrefRepository.class);
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final ProfileRepository profiles =
        mock(ProfileRepository.class);
    private final DeviceTokenRepository tokens =
        mock(DeviceTokenRepository.class);

    private final NotificationService service = new NotificationService(
        notifications, prefs, outbox, profiles);
    private final DeviceTokenService deviceTokens =
        new DeviceTokenService(tokens, profiles);

    private final UUID me = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();

    @Test
    void groupingIncrementsActorCount() {
        UUID postId = UUID.randomUUID();
        Notification existing = new Notification(me, "reaction", actor,
            "post", postId, "reaction:post:" + postId);
        UUID secondActor = UUID.randomUUID();
        when(prefs.findByIdProfileIdAndIdType(me, "reaction"))
            .thenReturn(List.of());
        when(notifications
            .findFirstByRecipientIdAndGroupKeyAndReadAtIsNull(
                me, "reaction:post:" + postId))
            .thenReturn(Optional.of(existing));

        service.notify(me, "reaction", secondActor, "post", postId);

        assertThat(existing.getActorCount()).isEqualTo(2);
        assertThat(existing.getActorId()).isEqualTo(secondActor);
        verify(notifications).save(existing);
        // Reaction email/push default off: no outbox rows.
        verify(outbox, never()).save(any());
    }

    @Test
    void selfNotificationSkipped() {
        service.notify(me, "reaction", me, "post", UUID.randomUUID());

        verify(notifications, never()).save(any());
        verify(outbox, never()).save(any());
        verify(prefs, never()).findByIdProfileIdAndIdType(any(), any());
    }

    @Test
    void messagePushWritesOutboxWithIdsOnly() {
        UUID conversationId = UUID.randomUUID();
        when(prefs.findByIdProfileIdAndIdType(me, "message"))
            .thenReturn(List.of());
        when(notifications
            .findFirstByRecipientIdAndGroupKeyAndReadAtIsNull(any(),
                any())).thenReturn(Optional.empty());

        service.notify(me, "message", actor, "conversation",
            conversationId);

        ArgumentCaptor<Outbox> captor =
            ArgumentCaptor.forClass(Outbox.class);
        verify(outbox).save(captor.capture());
        assertThat(captor.getValue().getTopic())
            .isEqualTo("notification.push");
        assertThat(captor.getValue().getPayload())
            .contains(me.toString())
            .contains(conversationId.toString())
            .doesNotContain("body");
    }

    @Test
    void prefsDefaultsAreConservative() {
        when(profiles.existsById(me)).thenReturn(true);
        when(prefs.findByIdProfileId(me)).thenReturn(List.of());

        List<PrefEntry> matrix = service.myPrefs(me).prefs();

        assertThat(matrix).hasSize(39);
        assertThat(enabled(matrix, "message", "in_app")).isTrue();
        assertThat(enabled(matrix, "reaction", "in_app")).isTrue();
        assertThat(enabled(matrix, "application_update", "email"))
            .isTrue();
        assertThat(enabled(matrix, "security", "email")).isTrue();
        assertThat(enabled(matrix, "job_alert", "email")).isTrue();
        assertThat(enabled(matrix, "message", "email")).isFalse();
        assertThat(enabled(matrix, "message", "push")).isTrue();
        assertThat(enabled(matrix, "message_request", "push")).isTrue();
        assertThat(enabled(matrix, "connection_request", "push"))
            .isTrue();
        assertThat(enabled(matrix, "reaction", "push")).isFalse();
    }

    @Test
    void deviceTokenReassignedToNewProfile() {
        UUID otherProfile = UUID.randomUUID();
        DeviceToken existing = new DeviceToken(otherProfile, "android",
            "token-value");
        when(profiles.existsById(me)).thenReturn(true);
        when(tokens.findByToken("token-value"))
            .thenReturn(Optional.of(existing));
        when(tokens.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));

        var response = deviceTokens.register(me,
            new DeviceTokenRequest("ios", "token-value"));

        assertThat(existing.getProfileId()).isEqualTo(me);
        assertThat(existing.getPlatform()).isEqualTo("ios");
        assertThat(response.platform()).isEqualTo("ios");
        assertThat(existing.getLastSeenAt()).isNotNull();
    }

    private boolean enabled(List<PrefEntry> matrix, String type,
                            String channel) {
        return matrix.stream()
            .filter(entry -> entry.type().equals(type)
                && entry.channel().equals(channel))
            .map(PrefEntry::enabled)
            .findFirst().orElseThrow();
    }
}
