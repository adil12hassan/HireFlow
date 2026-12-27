package tech.arqyon.hireflow.moderation;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyRepository;
import tech.arqyon.hireflow.content.CommentRepository;
import tech.arqyon.hireflow.content.PostRepository;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.JobRepository;
import tech.arqyon.hireflow.messaging.MessageRepository;
import tech.arqyon.hireflow.moderation.ModerationDtos.ModerationActionRequest;
import tech.arqyon.hireflow.moderation.ModerationDtos.ModerationActionResponse;
import tech.arqyon.hireflow.moderation.ModerationDtos.ModerationReportResponse;
import tech.arqyon.hireflow.moderation.ModerationDtos.PageResponse;
import tech.arqyon.hireflow.network.Report;
import tech.arqyon.hireflow.network.ReportRepository;
import tech.arqyon.hireflow.notifications.NotificationService;

/**
 * Staff moderation. Non-staff callers get 404 so the admin surface
 * does not leak. Every action writes a moderation_actions row and
 * an audit_log row in the same transaction.
 */
@Service
public class ModerationService {

    private static final Set<String> REPORT_STATUSES =
        Set.of("open", "reviewing", "actioned", "dismissed");

    private final ProfileRepository profiles;
    private final ReportRepository reports;
    private final PostRepository posts;
    private final CommentRepository comments;
    private final MessageRepository messages;
    private final JobRepository jobs;
    private final CompanyRepository companies;
    private final ModerationActionRepository actions;
    private final AuditLogRepository audit;
    private final NotificationService notifications;

    public ModerationService(ProfileRepository profiles,
                             ReportRepository reports,
                             PostRepository posts,
                             CommentRepository comments,
                             MessageRepository messages,
                             JobRepository jobs,
                             CompanyRepository companies,
                             ModerationActionRepository actions,
                             AuditLogRepository audit,
                             NotificationService notifications) {
        this.profiles = profiles;
        this.reports = reports;
        this.posts = posts;
        this.comments = comments;
        this.messages = messages;
        this.jobs = jobs;
        this.companies = companies;
        this.actions = actions;
        this.audit = audit;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public PageResponse<ModerationReportResponse> listReports(
            UUID staffId, String status, int page, int size) {
        requireStaff(staffId);
        String safeStatus = status == null ? "open" : status.trim();
        if (!REPORT_STATUSES.contains(safeStatus)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_status", "Unknown report status.");
        }
        Page<Report> result = reports
            .findByStatusOrderByCreatedAtDesc(safeStatus,
                PageRequest.of(Math.max(page, 0),
                    Math.min(Math.max(size, 1), 50)));
        Map<UUID, Profile> reporters = new HashMap<>();
        profiles.findAllById(result.getContent().stream()
                .map(Report::getReporterId)
                .collect(Collectors.toSet()))
            .forEach(p -> reporters.put(p.getId(), p));
        return new PageResponse<>(result.getContent().stream()
            .map(report -> ModerationReportResponse.from(report,
                reporters.get(report.getReporterId()),
                targetLabel(report))).toList(),
            result.getNumber(), result.getSize(),
            result.getTotalElements());
    }

    @Transactional
    public ModerationActionResponse act(UUID staffId, UUID reportId,
                                        ModerationActionRequest request) {
        requireStaff(staffId);
        Report report = reports.findById(reportId)
            .orElseThrow(() -> ApiException.notFound("Report"));
        String action = request.action();
        UUID affected = affectedProfile(report);
        switch (action) {
            case "warn" -> {
                // Record only, below.
            }
            case "remove_content" -> removeContent(report);
            case "restrict" -> setAccountStatus(report, "restricted");
            case "suspend" -> setAccountStatus(report, "suspended");
            case "restore" -> setAccountStatus(report, "active");
            case "dismiss_report" -> {
                // Status change below.
            }
            default -> throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_action", "Unknown moderation action.");
        }
        Instant now = Instant.now();
        report.setStatus("dismiss_report".equals(action)
            ? "dismissed" : "actioned");
        report.setResolvedAt(now);
        reports.save(report);
        actions.save(new ModerationAction(staffId, report.getId(),
            action, report.getTargetType(), report.getTargetId(),
            blankToNull(request.reason())));
        audit.save(new AuditLog(staffId,
            "moderation." + action, report.getTargetType(),
            report.getTargetId(),
            "{\"reportId\":\"" + report.getId() + "\"}"));
        if (affected != null && !"dismiss_report".equals(action)) {
            notifications.notify(affected, "security", staffId,
                "report", report.getId());
        }
        Profile reporter = profiles.findById(report.getReporterId())
            .orElse(null);
        return new ModerationActionResponse(
            ModerationReportResponse.from(report, reporter,
                targetLabel(report)), action);
    }

    private Profile requireStaff(UUID userId) {
        return profiles.findById(userId)
            .filter(Profile::isStaff)
            .orElseThrow(() -> ApiException.notFound("Moderation"));
    }

    private void removeContent(Report report) {
        Instant now = Instant.now();
        switch (report.getTargetType()) {
            case "post" -> posts.findById(report.getTargetId())
                .ifPresent(post -> {
                    if (post.getDeletedAt() == null) {
                        post.setDeletedAt(now);
                        posts.save(post);
                    }
                });
            case "comment" -> comments.findById(report.getTargetId())
                .ifPresent(comment -> {
                    if (comment.getDeletedAt() == null) {
                        comment.setDeletedAt(now);
                        comments.save(comment);
                    }
                });
            case "message" -> messages.findById(report.getTargetId())
                .ifPresent(message -> {
                    if (message.getDeletedAt() == null) {
                        message.setDeletedAt(now);
                        messages.save(message);
                    }
                });
            case "job" -> jobs.findById(report.getTargetId())
                .ifPresent(job -> {
                    job.setStatus("removed");
                    jobs.save(job);
                });
            case "company" -> companies.findById(report.getTargetId())
                .ifPresent(company -> {
                    if (company.getDeletedAt() == null) {
                        company.setDeletedAt(now);
                        companies.save(company);
                    }
                });
            default -> throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_target",
                "Content removal does not apply to this target.");
        }
    }

    private void setAccountStatus(Report report, String status) {
        if (!"profile".equals(report.getTargetType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_target",
                "Account status actions need a profile target.");
        }
        Profile target = profiles.findById(report.getTargetId())
            .orElseThrow(() -> ApiException.notFound("Profile"));
        target.setAccountStatus(status);
        profiles.save(target);
    }

    private UUID affectedProfile(Report report) {
        return switch (report.getTargetType()) {
            case "profile" -> report.getTargetId();
            case "post" -> posts.findById(report.getTargetId())
                .map(post -> post.getAuthorId()).orElse(null);
            case "comment" -> comments.findById(report.getTargetId())
                .map(comment -> comment.getAuthorId()).orElse(null);
            case "message" -> messages.findById(report.getTargetId())
                .map(message -> message.getSenderId()).orElse(null);
            case "job" -> jobs.findById(report.getTargetId())
                .map(job -> job.getPostedBy()).orElse(null);
            default -> null;
        };
    }

    private String targetLabel(Report report) {
        String label = switch (report.getTargetType()) {
            case "profile" -> profiles.findById(report.getTargetId())
                .map(Profile::getFullName).orElse(null);
            case "post" -> posts.findById(report.getTargetId())
                .map(post -> post.getBody()).orElse(null);
            case "comment" -> comments.findById(report.getTargetId())
                .map(comment -> comment.getBody()).orElse(null);
            case "message" -> messages.findById(report.getTargetId())
                .map(message -> message.getBody()).orElse(null);
            case "job" -> jobs.findById(report.getTargetId())
                .map(job -> job.getTitle()).orElse(null);
            case "company" -> companies.findById(report.getTargetId())
                .map(company -> company.getName()).orElse(null);
            default -> null;
        };
        if (label == null) {
            return null;
        }
        return label.length() <= 160 ? label
            : label.substring(0, 160);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
