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
 * A push device token. The token value is a credential-like secret:
 * it is never logged and never returned by the API.
 */
@Entity
@Table(name = "device_tokens")
public class DeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "profile_id", nullable = false)
    private UUID profileId;

    @Column(nullable = false)
    private String platform;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DeviceToken() {
    }

    public DeviceToken(UUID profileId, String platform, String token) {
        this.profileId = profileId;
        this.platform = platform;
        this.token = token;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        lastSeenAt = now;
    }

    /** Same physical device, possibly a new signed-in profile. */
    public void reassign(UUID profileId, String platform) {
        this.profileId = profileId;
        this.platform = platform;
        this.lastSeenAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getProfileId() { return profileId; }
    public String getPlatform() { return platform; }
    public String getToken() { return token; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public Instant getCreatedAt() { return createdAt; }
}
