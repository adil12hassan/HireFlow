package tech.arqyon.hireflow.jobs;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Minimal resume mapping for the application ownership check only.
 * Upload and storage arrive in a later section.
 */
@Entity
@Table(name = "resumes")
public class Resume {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "storage_path", nullable = false)
    private String storagePath;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(nullable = false)
    private String mime;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @Column(name = "is_default", nullable = false)
    private boolean defaultResume = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Resume() {
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public Instant getDeletedAt() { return deletedAt; }
}
