package tech.arqyon.hireflow.network;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A block is one-directional and never revealed to the blocked side. */
@Entity
@Table(name = "blocks")
public class Block {

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "blocker_id")
        private UUID blockerId;

        @Column(name = "blocked_id")
        private UUID blockedId;

        protected Id() {
        }

        public Id(UUID blockerId, UUID blockedId) {
            this.blockerId = blockerId;
            this.blockedId = blockedId;
        }

        public UUID getBlockerId() { return blockerId; }
        public UUID getBlockedId() { return blockedId; }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Id id)) {
                return false;
            }
            return Objects.equals(blockerId, id.blockerId)
                && Objects.equals(blockedId, id.blockedId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(blockerId, blockedId);
        }
    }

    @EmbeddedId
    private Id id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Block() {
    }

    public Block(UUID blockerId, UUID blockedId) {
        this.id = new Id(blockerId, blockedId);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Id getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
}
