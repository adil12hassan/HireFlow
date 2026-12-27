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
 * Media metadata for a post. Upload to Supabase Storage is a later
 * section; rows here reference already-uploaded storage paths only.
 */
@Entity
@Table(name = "post_media")
public class PostMedia {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "post_id", nullable = false)
    private UUID postId;

    @Column(name = "storage_path", nullable = false)
    private String storagePath;

    @Column(nullable = false)
    private String mime;

    private Integer width;
    private Integer height;

    @Column(name = "alt_text", length = 300)
    private String altText;

    @Column(nullable = false)
    private short position;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PostMedia() {
    }

    public PostMedia(UUID postId, String storagePath, String mime,
                     Integer width, Integer height, String altText,
                     short position) {
        this.postId = postId;
        this.storagePath = storagePath;
        this.mime = mime;
        this.width = width;
        this.height = height;
        this.altText = altText;
        this.position = position;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getPostId() { return postId; }
    public String getStoragePath() { return storagePath; }
    public String getMime() { return mime; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public String getAltText() { return altText; }
    public short getPosition() { return position; }
    public Instant getCreatedAt() { return createdAt; }
}
