package tech.arqyon.hireflow.notifications;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Transactional outbox row. Written in the same transaction as the
 * change that caused it; the worker that delivers email/push is the
 * next server section. Payload holds ids only, never message bodies
 * or device tokens.
 */
@Entity
@Table(name = "outbox")
public class Outbox {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String topic;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Outbox() {
    }

    public Outbox(String topic, String payload) {
        this.topic = topic;
        this.payload = payload;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        if (availableAt == null) {
            availableAt = now;
        }
    }

    public UUID getId() { return id; }
    public String getTopic() { return topic; }
    public String getPayload() { return payload; }
    public Instant getAvailableAt() { return availableAt; }
    public Instant getProcessedAt() { return processedAt; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public void setAvailableAt(Instant availableAt) {
        this.availableAt = availableAt;
    }
    public void setProcessedAt(Instant processedAt) {
        this.processedAt = processedAt;
    }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public void setLastError(String lastError) {
        this.lastError = lastError;
    }
}
