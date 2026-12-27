package tech.arqyon.hireflow.identity;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileDtos.CreateProfileRequest;
import tech.arqyon.hireflow.identity.ProfileDtos.ProfileResponse;
import tech.arqyon.hireflow.identity.ProfileDtos.UpdateProfileRequest;

@Service
public class ProfileService {

    private final ProfileRepository profiles;
    private final SlugGenerator slugs;

    public ProfileService(ProfileRepository profiles, SlugGenerator slugs) {
        this.profiles = profiles;
        this.slugs = slugs;
    }

    @Transactional(readOnly = true)
    public ProfileResponse me(UUID userId) {
        return ProfileResponse.from(requireProfile(userId));
    }

    @Transactional
    public ProfileResponse create(UUID userId, CreateProfileRequest request) {
        if (profiles.existsById(userId)) {
            throw ApiException.conflict("Profile already exists.");
        }
        String slug = uniqueSlug(request.fullName());
        Profile profile = new Profile(userId, slug, request.fullName().trim());
        profile.setHeadline(blankToNull(request.headline()));
        profile.setLocation(blankToNull(request.location()));
        profile.setOnboardingStep((short) 1);
        return ProfileResponse.from(profiles.save(profile));
    }

    @Transactional
    public ProfileResponse update(UUID userId, UpdateProfileRequest request) {
        Profile profile = requireProfile(userId);
        if (request.fullName() != null && !request.fullName().isBlank()) {
            profile.setFullName(request.fullName().trim());
        }
        if (request.headline() != null) {
            profile.setHeadline(blankToNull(request.headline()));
        }
        if (request.about() != null) {
            profile.setAbout(blankToNull(request.about()));
        }
        if (request.location() != null) {
            profile.setLocation(blankToNull(request.location()));
        }
        if (request.industry() != null) {
            profile.setIndustry(blankToNull(request.industry()));
        }
        if (request.websiteUrl() != null) {
            profile.setWebsiteUrl(blankToNull(request.websiteUrl()));
        }
        if (request.publicProfile() != null) {
            profile.setPublicProfile(request.publicProfile());
        }
        if (request.openToWork() != null) {
            profile.setOpenToWork(request.openToWork());
        }
        if (request.profileViewMode() != null) {
            profile.setProfileViewMode(request.profileViewMode());
        }
        return ProfileResponse.from(profiles.save(profile));
    }

    @Transactional(readOnly = true)
    public ProfileResponse publicProfile(String slug) {
        Profile profile = profiles
            .findBySlugIgnoreCaseAndDeletedAtIsNull(slug)
            .filter(Profile::isPublicProfile)
            .orElseThrow(() -> ApiException.notFound("Profile"));
        return ProfileResponse.from(profile);
    }

    private Profile requireProfile(UUID userId) {
        return profiles.findById(userId)
            .filter(profile -> profile.getDeletedAt() == null)
            .orElseThrow(() -> ApiException.notFound("Profile"));
    }

    private String uniqueSlug(String fullName) {
        String base = slugs.baseSlug(fullName);
        for (int suffix = 1; suffix <= 100; suffix++) {
            String candidate = slugs.withSuffix(base, suffix);
            if (!profiles.existsBySlugIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return base + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
