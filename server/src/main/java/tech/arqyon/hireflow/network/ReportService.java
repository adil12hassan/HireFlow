package tech.arqyon.hireflow.network;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyRepository;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.JobRepository;
import tech.arqyon.hireflow.network.NetworkDtos.CreateReportRequest;
import tech.arqyon.hireflow.network.NetworkDtos.PageResponse;
import tech.arqyon.hireflow.network.NetworkDtos.ReportResponse;

/**
 * Safety reports. Profile/company/job targets are checked through
 * their repositories; post/comment/message entities arrive in later
 * sections, so those targets are counted with plain SQL for now.
 * The moderation queue is a later section.
 */
@Service
public class ReportService {

    private static final Map<String, String> COUNT_SQL = Map.of(
        "post", "select count(*) from posts where id = ?",
        "comment", "select count(*) from comments where id = ?",
        "message", "select count(*) from messages where id = ?");

    private final ReportRepository reports;
    private final ProfileRepository profiles;
    private final CompanyRepository companies;
    private final JobRepository jobs;
    private final JdbcTemplate jdbc;

    public ReportService(ReportRepository reports,
                         ProfileRepository profiles,
                         CompanyRepository companies,
                         JobRepository jobs,
                         JdbcTemplate jdbc) {
        this.reports = reports;
        this.profiles = profiles;
        this.companies = companies;
        this.jobs = jobs;
        this.jdbc = jdbc;
    }

    @Transactional
    public ReportResponse create(UUID userId, CreateReportRequest request) {
        NetworkSupport.requireProfile(profiles, userId);
        if ("profile".equals(request.targetType())
                && userId.equals(request.targetId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "self_report",
                "You cannot report your own profile.");
        }
        requireTargetExists(request.targetType(), request.targetId());
        boolean duplicate = reports
            .existsByReporterIdAndTargetTypeAndTargetIdAndStatusIn(
                userId, request.targetType(), request.targetId(),
                List.of("open", "reviewing"));
        if (duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "already_reported",
                "You already reported this. It is in the queue.");
        }
        Report saved = reports.save(new Report(userId,
            request.targetType(), request.targetId(), request.reason(),
            NetworkSupport.blankToNull(request.details())));
        return ReportResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportResponse> myReports(UUID userId, int page,
                                                  int size) {
        NetworkSupport.requireProfile(profiles, userId);
        var pageable = NetworkSupport.page(page, size);
        var result = reports.findByReporterIdOrderByCreatedAtDesc(userId,
            pageable);
        return new PageResponse<>(
            result.getContent().stream().map(ReportResponse::from).toList(),
            pageable.getPageNumber(), pageable.getPageSize(),
            result.getTotalElements());
    }

    private void requireTargetExists(String targetType, UUID targetId) {
        boolean exists = switch (targetType) {
            case "profile" -> profiles.findById(targetId)
                .filter(p -> p.getDeletedAt() == null).isPresent();
            case "company" -> companies.findById(targetId)
                .filter(c -> c.getDeletedAt() == null).isPresent();
            case "job" -> jobs.existsById(targetId);
            default -> {
                Long count = jdbc.queryForObject(
                    COUNT_SQL.get(targetType), Long.class, targetId);
                yield count != null && count > 0;
            }
        };
        if (!exists) {
            throw ApiException.notFound("Report target");
        }
    }
}
