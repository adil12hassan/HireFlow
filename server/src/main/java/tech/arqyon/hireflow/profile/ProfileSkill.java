package tech.arqyon.hireflow.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "profile_skills")
public class ProfileSkill {

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "profile_id")
        private UUID profileId;

        @Column(name = "skill_id")
        private UUID skillId;

        protected Id() {
        }

        public Id(UUID profileId, UUID skillId) {
            this.profileId = profileId;
            this.skillId = skillId;
        }

        public UUID getProfileId() { return profileId; }
        public UUID getSkillId() { return skillId; }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Id id)) {
                return false;
            }
            return Objects.equals(profileId, id.profileId)
                && Objects.equals(skillId, id.skillId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(profileId, skillId);
        }
    }

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private short position = 0;

    protected ProfileSkill() {
    }

    public ProfileSkill(UUID profileId, UUID skillId, short position) {
        this.id = new Id(profileId, skillId);
        this.position = position;
    }

    public Id getId() { return id; }
    public short getPosition() { return position; }
    public void setPosition(short position) { this.position = position; }
}
