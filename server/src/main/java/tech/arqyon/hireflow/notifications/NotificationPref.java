package tech.arqyon.hireflow.notifications;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** One per-type, per-channel notification preference override. */
@Entity
@Table(name = "notification_prefs")
public class NotificationPref {

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private boolean enabled = true;

    protected NotificationPref() {
    }

    public NotificationPref(UUID profileId, String type, String channel,
                            boolean enabled) {
        this.id = new Id(profileId, type, channel);
        this.enabled = enabled;
    }

    public Id getId() { return id; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    @Embeddable
    public static class Id implements Serializable {

        @Column(name = "profile_id", nullable = false)
        private UUID profileId;

        @Column(nullable = false)
        private String type;

        @Column(nullable = false)
        private String channel;

        protected Id() {
        }

        public Id(UUID profileId, String type, String channel) {
            this.profileId = profileId;
            this.type = type;
            this.channel = channel;
        }

        public UUID getProfileId() { return profileId; }
        public String getType() { return type; }
        public String getChannel() { return channel; }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Id id)) {
                return false;
            }
            return Objects.equals(profileId, id.profileId)
                && Objects.equals(type, id.type)
                && Objects.equals(channel, id.channel);
        }

        @Override
        public int hashCode() {
            return Objects.hash(profileId, type, channel);
        }
    }
}
