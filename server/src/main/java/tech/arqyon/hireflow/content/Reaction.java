package tech.arqyon.hireflow.content;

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

/** One reaction per person per post. */
@Entity
@Table(name = "reactions")
public class Reaction {

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "post_id")
        private UUID postId;
        @Column(name = "profile_id")
        private UUID profileId;

        protected Id() {
        }

        public Id(UUID postId, UUID profileId) {
            this.postId = postId;
            this.profileId = profileId;
        }

        public UUID getPostId() { return postId; }
        public UUID getProfileId() { return profileId; }

        @Override
        public boolean equals(Object o) {
            return o instanceof Id other
                && Objects.equals(postId, other.postId)
                && Objects.equals(profileId, other.profileId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(postId, profileId);
        }
    }

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private String kind = "like";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Reaction() {
    }

    public Reaction(UUID postId, UUID profileId, String kind) {
        this.id = new Id(postId, profileId);
        this.kind = kind;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Id getId() { return id; }
    public String getKind() { return kind; }
    public Instant getCreatedAt() { return createdAt; }
    public void setKind(String kind) { this.kind = kind; }
}
