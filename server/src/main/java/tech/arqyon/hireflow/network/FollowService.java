package tech.arqyon.hireflow.network;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.Company;
import tech.arqyon.hireflow.company.CompanyRepository;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.network.NetworkDtos.CompanySummary;
import tech.arqyon.hireflow.network.NetworkDtos.FollowRequest;
import tech.arqyon.hireflow.network.NetworkDtos.FollowResponse;
import tech.arqyon.hireflow.network.NetworkDtos.FollowerCountResponse;
import tech.arqyon.hireflow.network.NetworkDtos.MyFollowsResponse;
import tech.arqyon.hireflow.network.NetworkDtos.ProfileSummary;
import tech.arqyon.hireflow.notifications.NotificationService;

/**
 * Follows for profiles and companies. The follows table has no primary
 * key (two partial unique indexes instead), so rows are handled with
 * plain SQL rather than a JPA entity with a nullable composite id.
 * Following twice is idempotent: 201 first time, 200 after that.
 */
@Service
public class FollowService {

    /** A follow plus whether this call created it. */
    public record FollowResult(FollowResponse follow, boolean created) {
    }

    private record FollowRow(UUID targetProfileId, UUID targetCompanyId,
                             Instant createdAt) {
    }

    private final JdbcTemplate jdbc;
    private final BlockRepository blocks;
    private final ProfileRepository profiles;
    private final CompanyRepository companies;
    private final NotificationService notifications;

    public FollowService(JdbcTemplate jdbc, BlockRepository blocks,
                         ProfileRepository profiles,
                         CompanyRepository companies,
                         NotificationService notifications) {
        this.jdbc = jdbc;
        this.blocks = blocks;
        this.profiles = profiles;
        this.companies = companies;
        this.notifications = notifications;
    }

    @Transactional
    public FollowResult follow(UUID userId, FollowRequest request) {
        boolean hasProfile = request.targetProfileId() != null;
        boolean hasCompany = request.targetCompanyId() != null;
        if (hasProfile == hasCompany) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_target",
                "Follow exactly one profile or one company.");
        }
        if (hasProfile && userId.equals(request.targetProfileId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "self_follow",
                "You cannot follow yourself.");
        }
        NetworkSupport.requireProfile(profiles, userId);
        Profile targetProfile = null;
        Company targetCompany = null;
        if (hasProfile) {
            targetProfile = NetworkSupport.requireTargetProfile(profiles,
                request.targetProfileId());
            if (blocks.existsBetween(userId, request.targetProfileId())) {
                throw ApiException.notFound("Profile");
            }
        } else {
            targetCompany = companies.findById(request.targetCompanyId())
                .filter(company -> company.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Company"));
        }
        FollowRow existing = findFollow(userId, request.targetProfileId(),
            request.targetCompanyId());
        if (existing != null) {
            return new FollowResult(response(targetProfile, targetCompany,
                existing.createdAt()), false);
        }
        Instant now = Instant.now();
        jdbc.update("""
            insert into follows (follower_id, target_profile_id,
                                 target_company_id, created_at)
            values (?, ?, ?, ?)
            """, userId, request.targetProfileId(),
            request.targetCompanyId(), Timestamp.from(now));
        if (hasProfile) {
            notifications.notify(request.targetProfileId(), "follow",
                userId, "profile", userId);
        }
        return new FollowResult(
            response(targetProfile, targetCompany, now), true);
    }

    @Transactional
    public void unfollowProfile(UUID userId, UUID profileId) {
        NetworkSupport.requireProfile(profiles, userId);
        jdbc.update("""
            delete from follows
            where follower_id = ? and target_profile_id = ?
            """, userId, profileId);
    }

    @Transactional
    public void unfollowCompany(UUID userId, UUID companyId) {
        NetworkSupport.requireProfile(profiles, userId);
        jdbc.update("""
            delete from follows
            where follower_id = ? and target_company_id = ?
            """, userId, companyId);
    }

    @Transactional(readOnly = true)
    public MyFollowsResponse myFollows(UUID userId) {
        NetworkSupport.requireProfile(profiles, userId);
        List<FollowRow> rows = jdbc.query("""
            select target_profile_id, target_company_id, created_at
            from follows where follower_id = ?
            order by created_at desc
            """, (rs, rowNum) -> new FollowRow(
                rs.getObject("target_profile_id", UUID.class),
                rs.getObject("target_company_id", UUID.class),
                rs.getTimestamp("created_at").toInstant()), userId);
        List<ProfileSummary> followedProfiles = rows.stream()
            .filter(row -> row.targetProfileId() != null)
            .flatMap(row -> profiles.findById(row.targetProfileId())
                .filter(p -> p.getDeletedAt() == null)
                .map(ProfileSummary::from).stream())
            .toList();
        List<CompanySummary> followedCompanies = rows.stream()
            .filter(row -> row.targetCompanyId() != null)
            .flatMap(row -> companies.findById(row.targetCompanyId())
                .filter(c -> c.getDeletedAt() == null)
                .map(CompanySummary::from).stream())
            .toList();
        return new MyFollowsResponse(followedProfiles, followedCompanies);
    }

    @Transactional(readOnly = true)
    public FollowerCountResponse profileFollowerCount(String slug) {
        Profile profile = profiles
            .findBySlugIgnoreCaseAndDeletedAtIsNull(slug)
            .filter(Profile::isPublicProfile)
            .orElseThrow(() -> ApiException.notFound("Profile"));
        Long count = jdbc.queryForObject(
            "select count(*) from follows where target_profile_id = ?",
            Long.class, profile.getId());
        return new FollowerCountResponse(count == null ? 0 : count);
    }

    @Transactional(readOnly = true)
    public FollowerCountResponse companyFollowerCount(String slug) {
        Company company = companies
            .findBySlugIgnoreCaseAndDeletedAtIsNull(slug)
            .orElseThrow(() -> ApiException.notFound("Company"));
        Long count = jdbc.queryForObject(
            "select count(*) from follows where target_company_id = ?",
            Long.class, company.getId());
        return new FollowerCountResponse(count == null ? 0 : count);
    }

    /** Block side effect: follows between the pair die both ways. */
    @Transactional
    public void deleteBetweenProfiles(UUID a, UUID b) {
        jdbc.update("""
            delete from follows
            where (follower_id = ? and target_profile_id = ?)
               or (follower_id = ? and target_profile_id = ?)
            """, a, b, b, a);
    }

    private FollowRow findFollow(UUID userId, UUID targetProfileId,
                                 UUID targetCompanyId) {
        List<FollowRow> rows = jdbc.query("""
            select target_profile_id, target_company_id, created_at
            from follows
            where follower_id = ?
              and target_profile_id is not distinct from ?
              and target_company_id is not distinct from ?
            """, (rs, rowNum) -> new FollowRow(
                rs.getObject("target_profile_id", UUID.class),
                rs.getObject("target_company_id", UUID.class),
                rs.getTimestamp("created_at").toInstant()),
            userId, targetProfileId, targetCompanyId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private FollowResponse response(Profile profile, Company company,
                                    Instant createdAt) {
        return new FollowResponse(
            profile == null ? null : ProfileSummary.from(profile),
            company == null ? null : CompanySummary.from(company),
            createdAt);
    }
}
