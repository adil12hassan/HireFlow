package tech.arqyon.hireflow.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;

class WorkerTest {

    @SuppressWarnings("unchecked")
    private final ObjectProvider<JavaMailSender> mailProvider =
        mock(ObjectProvider.class);

    @Test
    void unconfiguredPushRetriesWithBackoffNotFakeDelivery() {
        OutboxRepository outbox = mock(OutboxRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        Outbox row = new Outbox("notification.push",
            "{\"recipientId\":\"" + UUID.randomUUID() + "\"}");
        Instant now = Instant.now();
        when(outbox
            .findByProcessedAtIsNullAndAvailableAtLessThanEqualOrderByAvailableAtAscCreatedAtAsc(
                eq(now), any())).thenReturn(List.of(row));
        OutboxWorker worker = new OutboxWorker(outbox, jdbc,
            mailProvider, "", "", "http://localhost:3000");

        int processed = worker.processBatch(now);

        assertThat(processed).isEqualTo(1);
        assertThat(row.getAttempts()).isEqualTo(1);
        assertThat(row.getProcessedAt()).isNull();
        assertThat(row.getAvailableAt()).isAfter(now);
        assertThat(row.getLastError())
            .isEqualTo("provider_not_configured");
        verify(outbox).save(row);
    }

    @Test
    void unconfiguredEmailDeadLettersAfterFiveAttempts() {
        OutboxRepository outbox = mock(OutboxRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        Outbox row = new Outbox("notification.email",
            "{\"recipientId\":\"" + UUID.randomUUID() + "\"}");
        row.setAttempts(4);
        Instant now = Instant.now();
        when(outbox
            .findByProcessedAtIsNullAndAvailableAtLessThanEqualOrderByAvailableAtAscCreatedAtAsc(
                eq(now), any())).thenReturn(List.of(row));
        when(mailProvider.getIfAvailable()).thenReturn(null);
        OutboxWorker worker = new OutboxWorker(outbox, jdbc,
            mailProvider, "", "", "http://localhost:3000");

        worker.processBatch(now);

        assertThat(row.getAttempts()).isEqualTo(5);
        assertThat(row.getProcessedAt()).isEqualTo(now);
        assertThat(row.getLastError())
            .isEqualTo("provider_not_configured");
    }

    @Test
    void dueJobAlertNotifiesMatchesAndStampsRun() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        NotificationService notifications =
            mock(NotificationService.class);
        UUID alertId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        JobAlertRunner.DueAlert alert = new JobAlertRunner.DueAlert(
            alertId, profileId,
            "{\"keywords\":\"java\",\"location\":\"Lahore\"}",
            "daily", null);
        when(jdbc.queryForList(anyString(), eq(UUID.class), any(),
            any(), any(), any(), any())).thenReturn(List.of(jobId));
        JobAlertRunner runner =
            new JobAlertRunner(jdbc, notifications);
        Instant now = Instant.now();

        int matches = runner.processAlerts(List.of(alert), now);

        assertThat(matches).isEqualTo(1);
        verify(notifications).notify(profileId, "job_alert", null,
            "job", jobId);
        verify(jdbc).update(anyString(), any(), eq(alertId));
    }
}
