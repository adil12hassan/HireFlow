package tech.arqyon.hireflow.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A HireFlow profile. The id is the Supabase Auth user id. */
@Entity
@Table(name = "profiles")
public class Profile {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, columnDefinition = "citext")
    private String slug;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(length = 220)
    private String headline;

    @Column(length = 2600)
    private String about;

    private String location;
    private String industry;

    @Column(name = "avatar_path")
    private String avatarPath;

    @Column(name = "banner_path")
    private String bannerPath;

    @Column(name = "website_url")
    private String websiteUrl;

    @Column(name = "is_public", nullable = false)
    private boolean publicProfile = true;

    @Column(name = "open_to_work", nullable = false)
    private String openToWork = "off";

    @Column(name = "profile_view_mode", nullable = false)
    private String profileViewMode = "named";

    @Column(name = "onboarding_step", nullable = false)
    private short onboardingStep = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "is_staff", nullable = false)
    private boolean staff = false;

    @Column(name = "account_status", nullable = false)
    private String accountStatus = "active";

    protected Profile() {
    }

    public Profile(UUID id, String slug, String fullName) {
        this.id = id;
        this.slug = slug;
        this.fullName = fullName;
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
    public String getFullName() { return fullName; }
    public String getHeadline() { return headline; }
    public String getAbout() { return about; }
    public String getLocation() { return location; }
    public String getIndustry() { return industry; }
    public String getAvatarPath() { return avatarPath; }
    public String getBannerPath() { return bannerPath; }
    public String getWebsiteUrl() { return websiteUrl; }
    public boolean isPublicProfile() { return publicProfile; }
    public String getOpenToWork() { return openToWork; }
    public String getProfileViewMode() { return profileViewMode; }
    public short getOnboardingStep() { return onboardingStep; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public boolean isStaff() { return staff; }
    public String getAccountStatus() { return accountStatus; }

    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setHeadline(String headline) { this.headline = headline; }
    public void setAbout(String about) { this.about = about; }
    public void setLocation(String location) { this.location = location; }
    public void setIndustry(String industry) { this.industry = industry; }
    public void setWebsiteUrl(String websiteUrl) { this.websiteUrl = websiteUrl; }
    public void setPublicProfile(boolean publicProfile) {
        this.publicProfile = publicProfile;
    }
    public void setOpenToWork(String openToWork) { this.openToWork = openToWork; }
    public void setProfileViewMode(String profileViewMode) {
        this.profileViewMode = profileViewMode;
    }
    public void setOnboardingStep(short onboardingStep) {
        this.onboardingStep = onboardingStep;
    }
    public void setStaff(boolean staff) { this.staff = staff; }
    public void setAccountStatus(String accountStatus) {
        this.accountStatus = accountStatus;
    }
}
