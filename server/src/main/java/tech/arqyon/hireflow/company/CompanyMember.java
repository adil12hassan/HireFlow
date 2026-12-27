package tech.arqyon.hireflow.company;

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

/** Membership is a relationship: one profile can own one company and
 *  be an analyst at another. Roles: owner, editor, analyst. */
@Entity
@Table(name = "company_members")
public class CompanyMember {

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "company_id")
        private UUID companyId;

        @Column(name = "profile_id")
        private UUID profileId;

        protected Id() {
        }

        public Id(UUID companyId, UUID profileId) {
            this.companyId = companyId;
            this.profileId = profileId;
        }

        public UUID getCompanyId() { return companyId; }
        public UUID getProfileId() { return profileId; }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Id id)) {
                return false;
            }
            return Objects.equals(companyId, id.companyId)
                && Objects.equals(profileId, id.profileId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(companyId, profileId);
        }
    }

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private String role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CompanyMember() {
    }

    public CompanyMember(UUID companyId, UUID profileId, String role) {
        this.id = new Id(companyId, profileId);
        this.role = role;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Id getId() { return id; }
    public String getRole() { return role; }
    public Instant getCreatedAt() { return createdAt; }
    public void setRole(String role) { this.role = role; }
}
