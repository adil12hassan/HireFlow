package tech.arqyon.hireflow.notifications;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Delivers queued email/push from the transactional outbox.
 *
 * Honest delivery rule: when a provider is not configured the row
 * is retried with backoff and finally dead-lettered with
 * last_error provider_not_configured. Nothing is ever marked
 * delivered without a real provider accepting it. Push has no
 * FCM/APNs credentials yet, so push rows follow that path today.
 * Logs carry ids and error classes only, never bodies or tokens.
 */
@Component
public class OutboxWorker {

    private static final Logger log =
        LoggerFactory.getLogger(OutboxWorker.class);
    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    static final int MAX_ATTEMPTS = 5;

    static final class ProviderNotConfigured extends Exception {
    }

    private final OutboxRepository outbox;
    private final JdbcTemplate jdbc;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String smtpHost;
    private final String mailFrom;
    private final String appBaseUrl;

    public OutboxWorker(
            OutboxRepository outbox,
            JdbcTemplate jdbc,
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${hireflow.mail.from:}") String mailFrom,
            @Value("${hireflow.app.base-url:http://localhost:3000}")
            String appBaseUrl) {
        this.outbox = outbox;
        this.jdbc = jdbc;
        this.mailSender = mailSender;
        this.smtpHost = smtpHost;
        this.mailFrom = mailFrom;
        this.appBaseUrl = appBaseUrl;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    public void poll() {
        processBatch(Instant.now());
    }

    @Transactional
    public int processBatch(Instant now) {
        List<Outbox> pending = outbox
            .findByProcessedAtIsNullAndAvailableAtLessThanEqualOrderByAvailableAtAscCreatedAtAsc(
                now, PageRequest.of(0, 50));
        for (Outbox row : pending) {
            deliver(row, now);
            outbox.save(row);
        }
        return pending.size();
    }

    private void deliver(Outbox row, Instant now) {
        row.setAttempts(row.getAttempts() + 1);
        try {
            switch (row.getTopic()) {
                case "notification.email" -> sendEmail(row);
                case "notification.push" ->
                    throw new ProviderNotConfigured();
                default -> throw new IllegalStateException(
                    "unknown_topic");
            }
            row.setProcessedAt(now);
            row.setLastError(null);
        } catch (ProviderNotConfigured ex) {
            fail(row, now, "provider_not_configured");
        } catch (Exception ex) {
            log.warn("Outbox delivery failed id={} topic={} error={}",
                row.getId(), row.getTopic(),
                ex.getClass().getSimpleName());
            fail(row, now, ex.getClass().getSimpleName());
        }
    }

    private void fail(Outbox row, Instant now, String error) {
        row.setLastError(error);
        if (row.getAttempts() >= MAX_ATTEMPTS) {
            // Dead letter: stop retrying, keep the reason visible.
            row.setProcessedAt(now);
        } else {
            long backoffMinutes =
                (long) row.getAttempts() * row.getAttempts();
            row.setAvailableAt(now.plusSeconds(backoffMinutes * 60));
        }
    }

    private void sendEmail(Outbox row) throws Exception {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || smtpHost == null || smtpHost.isBlank()
                || mailFrom == null || mailFrom.isBlank()) {
            throw new ProviderNotConfigured();
        }
        JsonNode payload = MAPPER.readTree(row.getPayload());
        UUID recipientId = UUID.fromString(
            payload.path("recipientId").asString());
        String type = payload.path("type").asString("notification");
        List<String> emails = jdbc.queryForList(
            "select email from auth.users where id = ?",
            String.class, recipientId);
        if (emails.isEmpty() || emails.get(0) == null
                || emails.get(0).isBlank()) {
            throw new IllegalStateException("recipient_not_found");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(emails.get(0));
        message.setSubject("HireFlow: " + type.replace('_', ' '));
        message.setText("You have a new HireFlow notification ("
            + type.replace('_', ' ') + "). Open HireFlow to view it: "
            + appBaseUrl + "/notifications");
        sender.send(message);
    }
}
