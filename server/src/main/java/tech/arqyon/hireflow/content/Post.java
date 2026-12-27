package tech.arqyon.hireflow.content;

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
 * A feed post. Author is always a profile; company_id is set for
 * company posts. The generated search tsvector column is deliberately
 * not mapped.
 */
@Entity
@Table(name = "posts")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(name = "company_id")
    private UUID companyId;

    @Column(length = 3000)
    private String body;

    @Column(nullable = false)
    private String audience = "public";

    @Column(name = "comments_enabled", nullable = false)
    private boolean commentsEnabled = true;

    @Column(name = "reaction_count", nullable = false)
    private int reactionCount;

    @Column(name = "comment_count", nullable = false)
    private int commentCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "edited_at")
    private Instant editedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Post() {
    }

    public Post(UUID authorId, UUID companyId, String body,
                String audience, boolean commentsEnabled) {
        this.authorId = authorId;
        this.companyId = companyId;
        this.body = body;
        this.audience = audience;
        this.commentsEnabled = commentsEnabled;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getAuthorId() { return authorId; }
    public UUID getCompanyId() { return companyId; }
    public String getBody() { return body; }
    public String getAudience() { return audience; }
    public boolean isCommentsEnabled() { return commentsEnabled; }
    public int getReactionCount() { return reactionCount; }
    public int getCommentCount() { return commentCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEditedAt() { return editedAt; }
    public Instant getDeletedAt() { return deletedAt; }

    public void setBody(String body) { this.body = body; }
    public void setAudience(String audience) { this.audience = audience; }
    public void setCommentsEnabled(boolean commentsEnabled) {
        this.commentsEnabled = commentsEnabled;
    }
    public void setEditedAt(Instant editedAt) { this.editedAt = editedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
}
