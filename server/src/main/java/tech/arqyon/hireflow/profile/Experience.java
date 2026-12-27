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
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "experiences")
public class Experience {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "profile_id", nullable = false)
    private UUID profileId;

    @Column(name = "company_id")
    private UUID companyId;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(nullable = false)
    private String title;

    @Column(name = "employment_type")
    private String employmentType;

    private String location;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private short position = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Experience() {
    }

    public Experience(UUID profileId, String companyName, String title,
                      LocalDate startDate) {
        this.profileId = profileId;
        this.companyName = companyName;
        this.title = title;
        this.startDate = startDate;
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
    public UUID getCompanyId() { return companyId; }
    public String getCompanyName() { return companyName; }
    public String getTitle() { return title; }
    public String getEmploymentType() { return employmentType; }
    public String getLocation() { return location; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public String getDescription() { return description; }
    public short getPosition() { return position; }

    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public void setTitle(String title) { this.title = title; }
    public void setEmploymentType(String employmentType) {
        this.employmentType = employmentType;
    }
    public void setLocation(String location) { this.location = location; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public void setDescription(String description) { this.description = description; }
    public void setPosition(short position) { this.position = position; }
}
