package tech.arqyon.hireflow.messaging;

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

/**
 * Membership with a state: active (in the inbox), request (waiting in
 * message requests) or declined. Muted members get no message
 * notifications for this conversation.
 */
@Entity
@Table(name = "conversation_members")
public class ConversationMember {

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private String state = "active";

    @Column(name = "last_read_at")
    private Instant lastReadAt;

    @Column(nullable = false)
    private boolean muted;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    protected ConversationMember() {
    }

    public ConversationMember(UUID conversationId, UUID profileId,
                              String state) {
        this.id = new Id(conversationId, profileId);
        this.state = state;
    }

    @PrePersist
    void onCreate() {
        joinedAt = Instant.now();
    }

    public Id getId() { return id; }
    public String getState() { return state; }
    public Instant getLastReadAt() { return lastReadAt; }
    public boolean isMuted() { return muted; }
    public Instant getJoinedAt() { return joinedAt; }

    public void setState(String state) { this.state = state; }
    public void setLastReadAt(Instant lastReadAt) {
        this.lastReadAt = lastReadAt;
    }
    public void setMuted(boolean muted) { this.muted = muted; }

    @Embeddable
    public static class Id implements Serializable {

        @Column(name = "conversation_id", nullable = false)
        private UUID conversationId;

        @Column(name = "profile_id", nullable = false)
        private UUID profileId;

        protected Id() {
        }

        public Id(UUID conversationId, UUID profileId) {
            this.conversationId = conversationId;
            this.profileId = profileId;
        }

        public UUID getConversationId() { return conversationId; }
        public UUID getProfileId() { return profileId; }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Id id)) {
                return false;
            }
            return Objects.equals(conversationId, id.conversationId)
                && Objects.equals(profileId, id.profileId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(conversationId, profileId);
        }
    }
}
