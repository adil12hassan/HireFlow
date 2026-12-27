package tech.arqyon.hireflow.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "educations")
public class Education {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "profile_id", nullable = false)
    private UUID profileId;

    @Column(name = "school_name", nullable = false)
    private String schoolName;

    private String degree;

    @Column(name = "field_of_study")
    private String fieldOfStudy;

    @Column(name = "start_year")
    private Short startYear;

    @Column(name = "end_year")
    private Short endYear;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private short position = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Education() {
    }

    public Education(UUID profileId, String schoolName) {
        this.profileId = profileId;
        this.schoolName = schoolName;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getProfileId() { return profileId; }
    public String getSchoolName() { return schoolName; }
    public String getDegree() { return degree; }
    public String getFieldOfStudy() { return fieldOfStudy; }
    public Short getStartYear() { return startYear; }
    public Short getEndYear() { return endYear; }
    public String getDescription() { return description; }
    public short getPosition() { return position; }

    public void setSchoolName(String schoolName) { this.schoolName = schoolName; }
    public void setDegree(String degree) { this.degree = degree; }
    public void setFieldOfStudy(String fieldOfStudy) {
        this.fieldOfStudy = fieldOfStudy;
    }
    public void setStartYear(Short startYear) { this.startYear = startYear; }
    public void setEndYear(Short endYear) { this.endYear = endYear; }
    public void setDescription(String description) { this.description = description; }
    public void setPosition(short position) { this.position = position; }
}
