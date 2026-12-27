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

/**
 * One in-app notification. Unread rows group by group_key, so ten
 * reactions on one post stay one row with actor_count 10.
 */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "recipient_id", nullable = false)
    private UUID recipientId;

    @Column(nullable = false)
    private String type;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "target_type")
    private String targetType;

    @Column(name = "target_id")
    private UUID targetId;

    @Column(name = "group_key", nullable = false)
    private String groupKey;

    @Column(name = "actor_count", nullable = false)
    private int actorCount = 1;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Notification() {
    }

    public Notification(UUID recipientId, String type, UUID actorId,
                        String targetType, UUID targetId, String groupKey) {
        this.recipientId = recipientId;
        this.type = type;
        this.actorId = actorId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.groupKey = groupKey;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    /** Another actor joined this unread group. */
    public void addActor(UUID actorId) {
        this.actorId = actorId;
        this.actorCount++;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getRecipientId() { return recipientId; }
    public String getType() { return type; }
    public UUID getActorId() { return actorId; }
    public String getTargetType() { return targetType; }
    public UUID getTargetId() { return targetId; }
    public String getGroupKey() { return groupKey; }
    public int getActorCount() { return actorCount; }
    public Instant getReadAt() { return readAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setReadAt(Instant readAt) { this.readAt = readAt; }
}
