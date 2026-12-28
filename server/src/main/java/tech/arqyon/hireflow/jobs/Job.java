package tech.arqyon.hireflow.jobs;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A job posting. The generated search tsvector column is deliberately
 * not mapped; public search uses ILIKE for now.
 */
@Entity
@Table(name = "jobs")
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "posted_by", nullable = false)
    private UUID postedBy;

    @Column(name = "company_id")
    private UUID companyId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 10000)
    private String description;

    private String location;

    @Column(nullable = false)
    private String workplace;

    @Column(name = "job_type", nullable = false)
    private String jobType;

    private String level;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 3, columnDefinition = "char(3)")
    private String currency;

    @Column(name = "apply_url")
    private String applyUrl;

    @Column(nullable = false)
    private String status = "draft";

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "last_reviewed_at")
    private Instant lastReviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Job() {
    }

    public Job(UUID postedBy, UUID companyId, String title,
               String description, String workplace, String jobType) {
        this.postedBy = postedBy;
        this.companyId = companyId;
        this.title = title;
        this.description = description;
        this.workplace = workplace;
        this.jobType = jobType;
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

    public boolean isOpenAndUnexpired(Instant now) {
        return "open".equals(status)
            && (expiresAt == null || expiresAt.isAfter(now));
    }

    public UUID getId() { return id; }
    public UUID getPostedBy() { return postedBy; }
    public UUID getCompanyId() { return companyId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public String getWorkplace() { return workplace; }
    public String getJobType() { return jobType; }
    public String getLevel() { return level; }
    public Integer getSalaryMin() { return salaryMin; }
    public Integer getSalaryMax() { return salaryMax; }
    public String getCurrency() { return currency; }
    public String getApplyUrl() { return applyUrl; }
    public String getStatus() { return status; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getLastReviewedAt() { return lastReviewedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) {
        this.description = description;
    }
    public void setLocation(String location) { this.location = location; }
    public void setWorkplace(String workplace) { this.workplace = workplace; }
    public void setJobType(String jobType) { this.jobType = jobType; }
    public void setLevel(String level) { this.level = level; }
    public void setSalaryMin(Integer salaryMin) { this.salaryMin = salaryMin; }
    public void setSalaryMax(Integer salaryMax) { this.salaryMax = salaryMax; }
    public void setCurrency(String currency) { this.currency = currency; }
    public void setApplyUrl(String applyUrl) { this.applyUrl = applyUrl; }
    public void setStatus(String status) { this.status = status; }
    public void setPublishedAt(Instant publishedAt) {
        this.publishedAt = publishedAt;
    }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public void setLastReviewedAt(Instant lastReviewedAt) {
        this.lastReviewedAt = lastReviewedAt;
    }
}
