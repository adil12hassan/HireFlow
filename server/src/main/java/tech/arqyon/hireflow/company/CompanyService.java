package tech.arqyon.hireflow.company;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyDtos.AddMemberRequest;
import tech.arqyon.hireflow.company.CompanyDtos.CompanyResponse;
import tech.arqyon.hireflow.company.CompanyDtos.CreateCompanyRequest;
import tech.arqyon.hireflow.company.CompanyDtos.MemberResponse;
import tech.arqyon.hireflow.company.CompanyDtos.MyCompanyResponse;
import tech.arqyon.hireflow.company.CompanyDtos.UpdateCompanyRequest;
import tech.arqyon.hireflow.company.CompanyDtos.UpdateMemberRequest;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.identity.SlugGenerator;

/**
 * Companies and membership. A company page is public, so a caller who
 * can see it but lacks the role gets 403; a deleted company is 404.
 * Every company always keeps at least one owner.
 */
@Service
public class CompanyService {

    public static final String OWNER = "owner";
    public static final String EDITOR = "editor";
    public static final String ANALYST = "analyst";

    private final CompanyRepository companies;
    private final CompanyMemberRepository members;
    private final ProfileRepository profiles;
    private final SlugGenerator slugs;

    public CompanyService(CompanyRepository companies,
                          CompanyMemberRepository members,
                          ProfileRepository profiles,
                          SlugGenerator slugs) {
        this.companies = companies;
        this.members = members;
        this.profiles = profiles;
        this.slugs = slugs;
    }

    @Transactional
    public CompanyResponse create(UUID userId, CreateCompanyRequest request) {
        requireProfile(userId);
        Company company = new Company(
            uniqueSlug(request.name()), request.name().trim());
        company.setTagline(blankToNull(request.tagline()));
        company.setAbout(blankToNull(request.about()));
        company.setWebsiteUrl(blankToNull(request.websiteUrl()));
        company.setIndustry(blankToNull(request.industry()));
        company.setSizeRange(request.sizeRange());
        company.setHeadquarters(blankToNull(request.headquarters()));
        Company saved = companies.save(company);
        members.save(new CompanyMember(saved.getId(), userId, OWNER));
        return CompanyResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public CompanyResponse publicCompany(String slug) {
        return companies.findBySlugIgnoreCaseAndDeletedAtIsNull(slug)
            .map(CompanyResponse::from)
            .orElseThrow(() -> ApiException.notFound("Company"));
    }

    @Transactional
    public CompanyResponse update(UUID userId, UUID companyId,
                                  UpdateCompanyRequest request) {
        requireProfile(userId);
        Company company = requireCompany(companyId);
        requireRole(userId, companyId, Set.of(OWNER, EDITOR));
        if (request.name() != null && !request.name().isBlank()) {
            company.setName(request.name().trim());
        }
        if (request.tagline() != null) {
            company.setTagline(blankToNull(request.tagline()));
        }
        if (request.about() != null) {
            company.setAbout(blankToNull(request.about()));
        }
        if (request.websiteUrl() != null) {
            company.setWebsiteUrl(blankToNull(request.websiteUrl()));
        }
        if (request.industry() != null) {
            company.setIndustry(blankToNull(request.industry()));
        }
        if (request.sizeRange() != null) {
            company.setSizeRange(request.sizeRange());
        }
        if (request.headquarters() != null) {
            company.setHeadquarters(blankToNull(request.headquarters()));
        }
        return CompanyResponse.from(companies.save(company));
    }

    @Transactional(readOnly = true)
    public List<MyCompanyResponse> myCompanies(UUID userId) {
        requireProfile(userId);
        return members.findByIdProfileId(userId).stream()
            .flatMap(member -> companies.findById(member.getId().getCompanyId())
                .filter(company -> company.getDeletedAt() == null)
                .map(company -> new MyCompanyResponse(
                    CompanyResponse.from(company), member.getRole()))
                .stream())
            .toList();
    }

    @Transactional
    public MemberResponse addMember(UUID userId, UUID companyId,
                                    AddMemberRequest request) {
        requireProfile(userId);
        requireCompany(companyId);
        requireRole(userId, companyId, Set.of(OWNER));
        if (!profiles.existsById(request.profileId())) {
            throw ApiException.notFound("Profile");
        }
        if (members.findByIdCompanyIdAndIdProfileId(
                companyId, request.profileId()).isPresent()) {
            throw ApiException.conflict(
                "This profile is already a company member.");
        }
        return MemberResponse.from(members.save(new CompanyMember(
            companyId, request.profileId(), request.role())));
    }

    @Transactional
    public MemberResponse updateMember(UUID userId, UUID companyId,
                                       UUID profileId,
                                       UpdateMemberRequest request) {
        requireProfile(userId);
        requireCompany(companyId);
        requireRole(userId, companyId, Set.of(OWNER));
        CompanyMember member = requireMember(companyId, profileId);
        if (OWNER.equals(member.getRole()) && !OWNER.equals(request.role())) {
            requireAnotherOwner(companyId);
        }
        member.setRole(request.role());
        return MemberResponse.from(members.save(member));
    }

    @Transactional
    public void removeMember(UUID userId, UUID companyId, UUID profileId) {
        requireProfile(userId);
        requireCompany(companyId);
        requireRole(userId, companyId, Set.of(OWNER));
        CompanyMember member = requireMember(companyId, profileId);
        if (OWNER.equals(member.getRole())) {
            requireAnotherOwner(companyId);
        }
        members.delete(member);
    }

    /** Role of a profile in a company, empty when not a member. */
    @Transactional(readOnly = true)
    public Optional<String> roleOf(UUID userId, UUID companyId) {
        return members.findByIdCompanyIdAndIdProfileId(companyId, userId)
            .map(CompanyMember::getRole);
    }

    public void requireRole(UUID userId, UUID companyId, Set<String> allowed) {
        String role = roleOf(userId, companyId).orElse(null);
        if (role == null || !allowed.contains(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden",
                "You do not have permission for this company.");
        }
    }

    public Company requireCompany(UUID companyId) {
        return companies.findById(companyId)
            .filter(company -> company.getDeletedAt() == null)
            .orElseThrow(() -> ApiException.notFound("Company"));
    }

    private CompanyMember requireMember(UUID companyId, UUID profileId) {
        return members.findByIdCompanyIdAndIdProfileId(companyId, profileId)
            .orElseThrow(() -> ApiException.notFound("Company member"));
    }

    private void requireAnotherOwner(UUID companyId) {
        if (members.countByIdCompanyIdAndRole(companyId, OWNER) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "last_owner",
                "A company must keep at least one owner.");
        }
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }

    private String uniqueSlug(String name) {
        String base = slugs.baseSlug(name);
        if (base.length() > 59) {
            base = base.substring(0, 59).replaceAll("-+$", "");
        }
        for (int suffix = 1; suffix <= 100; suffix++) {
            String candidate = slugs.withSuffix(base, suffix);
            if (candidate.length() <= 60
                    && !companies.existsBySlugIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return base.substring(0, Math.min(base.length(), 51))
            + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
