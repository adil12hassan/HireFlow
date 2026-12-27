package tech.arqyon.hireflow.company;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class CompanyDtos {

    private CompanyDtos() {
    }

    private static final String SIZE_RANGE =
        "1-10|11-50|51-200|201-500|501-1000|1001-5000|5001-10000|10001\\+";
    private static final String ROLE = "owner|editor|analyst";

    public record CreateCompanyRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 160) String tagline,
            @Size(max = 4000) String about,
            @Size(max = 300) String websiteUrl,
            @Size(max = 120) String industry,
            @Pattern(regexp = SIZE_RANGE) String sizeRange,
            @Size(max = 160) String headquarters) {
    }

    public record UpdateCompanyRequest(
            @Size(max = 120) String name,
            @Size(max = 160) String tagline,
            @Size(max = 4000) String about,
            @Size(max = 300) String websiteUrl,
            @Size(max = 120) String industry,
            @Pattern(regexp = SIZE_RANGE) String sizeRange,
            @Size(max = 160) String headquarters) {
    }

    public record CompanyResponse(
            UUID id, String slug, String name, String tagline, String about,
            String websiteUrl, String logoPath, String bannerPath,
            String industry, String sizeRange, String headquarters,
            Instant createdAt) {

        static CompanyResponse from(Company c) {
            return new CompanyResponse(c.getId(), c.getSlug(), c.getName(),
                c.getTagline(), c.getAbout(), c.getWebsiteUrl(),
                c.getLogoPath(), c.getBannerPath(), c.getIndustry(),
                c.getSizeRange(), c.getHeadquarters(), c.getCreatedAt());
        }
    }

    public record MyCompanyResponse(CompanyResponse company, String role) {
    }

    public record AddMemberRequest(
            @NotNull UUID profileId,
            @NotBlank @Pattern(regexp = ROLE) String role) {
    }

    public record UpdateMemberRequest(
            @NotBlank @Pattern(regexp = ROLE) String role) {
    }

    public record MemberResponse(UUID companyId, UUID profileId, String role) {

        static MemberResponse from(CompanyMember m) {
            return new MemberResponse(m.getId().getCompanyId(),
                m.getId().getProfileId(), m.getRole());
        }
    }
}
