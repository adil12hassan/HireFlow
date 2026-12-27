package tech.arqyon.hireflow.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ProfileDtos {

    private ProfileDtos() {
    }

    public record CreateProfileRequest(
            @NotBlank @Size(max = 100) String fullName,
            @Size(max = 220) String headline,
            @Size(max = 120) String location) {
    }

    public record UpdateProfileRequest(
            @Size(max = 100) String fullName,
            @Size(max = 220) String headline,
            @Size(max = 2600) String about,
            @Size(max = 120) String location,
            @Size(max = 120) String industry,
            @Size(max = 300) String websiteUrl,
            Boolean publicProfile,
            @Pattern(regexp = "off|recruiters|everyone") String openToWork,
            @Pattern(regexp = "named|partial|private") String profileViewMode) {
    }

    public record ProfileResponse(
            UUID id,
            String slug,
            String fullName,
            String headline,
            String about,
            String location,
            String industry,
            String avatarPath,
            String bannerPath,
            String websiteUrl,
            boolean publicProfile,
            String openToWork,
            String profileViewMode,
            short onboardingStep,
            Instant createdAt) {

        public static ProfileResponse from(Profile profile) {
            return new ProfileResponse(
                profile.getId(),
                profile.getSlug(),
                profile.getFullName(),
                profile.getHeadline(),
                profile.getAbout(),
                profile.getLocation(),
                profile.getIndustry(),
                profile.getAvatarPath(),
                profile.getBannerPath(),
                profile.getWebsiteUrl(),
                profile.isPublicProfile(),
                profile.getOpenToWork(),
                profile.getProfileViewMode(),
                profile.getOnboardingStep(),
                profile.getCreatedAt());
        }
    }
}
