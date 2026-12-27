package tech.arqyon.hireflow.company;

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
@Table(name = "companies")
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, columnDefinition = "citext")
    private String slug;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 160)
    private String tagline;

    @Column(length = 4000)
    private String about;

    @Column(name = "website_url")
    private String websiteUrl;

    @Column(name = "logo_path")
    private String logoPath;

    @Column(name = "banner_path")
    private String bannerPath;

    private String industry;

    @Column(name = "size_range")
    private String sizeRange;

    private String headquarters;

    @Column(name = "domain_verified_at")
    private Instant domainVerifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Company() {
    }

    public Company(String slug, String name) {
        this.slug = slug;
        this.name = name;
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
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getTagline() { return tagline; }
    public String getAbout() { return about; }
    public String getWebsiteUrl() { return websiteUrl; }
    public String getLogoPath() { return logoPath; }
    public String getBannerPath() { return bannerPath; }
    public String getIndustry() { return industry; }
    public String getSizeRange() { return sizeRange; }
    public String getHeadquarters() { return headquarters; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeletedAt() { return deletedAt; }

    public void setName(String name) { this.name = name; }
    public void setTagline(String tagline) { this.tagline = tagline; }
    public void setAbout(String about) { this.about = about; }
    public void setWebsiteUrl(String websiteUrl) {
        this.websiteUrl = websiteUrl;
    }
    public void setIndustry(String industry) { this.industry = industry; }
    public void setSizeRange(String sizeRange) { this.sizeRange = sizeRange; }
    public void setHeadquarters(String headquarters) {
        this.headquarters = headquarters;
    }
    public void setDeletedAt(Instant deletedAt) {
        this.deletedAt = deletedAt;
    }
}
