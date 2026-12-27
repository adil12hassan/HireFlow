package tech.arqyon.hireflow.jobs;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.ApplicationDtos.AnswerRequest;
import tech.arqyon.hireflow.jobs.ApplicationDtos.AnswerResponse;
import tech.arqyon.hireflow.jobs.ApplicationDtos.ApplicationResponse;
import tech.arqyon.hireflow.jobs.ApplicationDtos.ApplyRequest;
import tech.arqyon.hireflow.jobs.ApplicationDtos.EventResponse;
import tech.arqyon.hireflow.jobs.ApplicationDtos.StatusRequest;
import tech.arqyon.hireflow.notifications.NotificationService;

/**
 * Applications with true status: every change appends an event, and
 * the applicant always sees the real pipeline state and timeline.
 */
@Service
public class ApplicationService {

    private static final Set<String> TERMINAL =
        Set.of("hired", "rejected", "withdrawn");

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
        "submitted", Set.of("viewed", "shortlisted", "rejected"),
        "viewed", Set.of("shortlisted", "interview", "rejected"),
        "shortlisted", Set.of("interview", "rejected"),
        "interview", Set.of("offer", "rejected"),
        "offer", Set.of("hired", "rejected"));

    private final ApplicationRepository applications;
    private final ApplicationAnswerRepository answers;
    private final ApplicationEventRepository events;
    private final JobQuestionRepository questions;
    private final ResumeRepository resumes;
    private final ProfileRepository profiles;
    private final JobService jobService;
    private final NotificationService notifications;

    public ApplicationService(ApplicationRepository applications,
                              ApplicationAnswerRepository answers,
                              ApplicationEventRepository events,
                              JobQuestionRepository questions,
                              ResumeRepository resumes,
                              ProfileRepository profiles,
                              JobService jobService,
                              NotificationService notifications) {
        this.applications = applications;
        this.answers = answers;
        this.events = events;
        this.questions = questions;
        this.resumes = resumes;
        this.profiles = profiles;
        this.jobService = jobService;
        this.notifications = notifications;
    }

    @Transactional
    public ApplicationResponse apply(UUID userId, UUID jobId,
                                     ApplyRequest request) {
        requireProfile(userId);
        Job job = jobService.requireJob(jobId);
        if (!job.isOpenAndUnexpired(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "job_not_open",
                "This job is not open for applications.");
        }
        if (job.getPostedBy().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "own_job",
                "You cannot apply to your own job.");
        }
        if (applications.existsByJobIdAndApplicantId(jobId, userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "already_applied",
                "You have already applied to this job.");
        }
        if (request.resumeId() != null) {
            resumes.findByIdAndOwnerIdAndDeletedAtIsNull(
                    request.resumeId(), userId)
                .orElseThrow(() -> ApiException.notFound("Resume"));
        }
        List<AnswerRequest> given = request.answers() == null
            ? List.of() : request.answers();
        Set<UUID> questionIds = questions.findByJobIdOrderByPositionAsc(jobId)
            .stream().map(JobQuestion::getId).collect(Collectors.toSet());
        Set<UUID> answered = new HashSet<>();
        for (AnswerRequest answer : given) {
            if (!questionIds.contains(answer.questionId())
                    || !answered.add(answer.questionId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                    "invalid_answer",
                    "Answers must reference this job's questions once.");
            }
        }
        Application application = applications.save(new Application(
            jobId, userId, request.resumeId(),
            blankToNull(request.coverNote())));
        for (AnswerRequest answer : given) {
            answers.save(new ApplicationAnswer(application.getId(),
                answer.questionId(), JsonValues.toText(answer.value())));
        }
        events.save(new ApplicationEvent(application.getId(), null,
            "submitted", userId, null));
        notifications.notify(job.getPostedBy(),
            "application_received", userId, "application",
            application.getId());
        return response(application);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> myApplications(UUID userId) {
        requireProfile(userId);
        return responses(
            applications.findByApplicantIdOrderByCreatedAtDesc(userId));
    }

    @Transactional
    public ApplicationResponse withdraw(UUID userId, UUID applicationId) {
        requireProfile(userId);
        Application application = applications.findById(applicationId)
            .filter(app -> app.getApplicantId().equals(userId))
            .orElseThrow(() -> ApiException.notFound("Application"));
        if (TERMINAL.contains(application.getStatus())) {
            throw invalidTransition(application.getStatus(), "withdrawn");
        }
        String from = application.getStatus();
        application.setStatus("withdrawn");
        applications.save(application);
        events.save(new ApplicationEvent(application.getId(), from,
            "withdrawn", userId, null));
        return response(application);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> pipeline(UUID userId, UUID jobId,
                                              String status) {
        requireProfile(userId);
        Job job = jobService.requireJob(jobId);
        if (!jobService.canViewPipeline(userId, job)) {
            if (job.isOpenAndUnexpired(Instant.now())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "forbidden",
                    "You do not have permission for this pipeline.");
            }
            throw ApiException.notFound("Job");
        }
        List<Application> result = status == null || status.isBlank()
            ? applications.findByJobIdOrderByCreatedAtAsc(jobId)
            : applications.findByJobIdAndStatusOrderByCreatedAtAsc(
                jobId, status);
        return responses(result);
    }

    @Transactional
    public ApplicationResponse changeStatus(UUID userId,
                                            UUID applicationId,
                                            StatusRequest request) {
        requireProfile(userId);
        Application application = applications.findById(applicationId)
            .orElseThrow(() -> ApiException.notFound("Application"));
        Job job = jobService.requireJob(application.getJobId());
        if (!jobService.canManage(userId, job)) {
            if (job.isOpenAndUnexpired(Instant.now())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "forbidden",
                    "You do not have permission for this application.");
            }
            throw ApiException.notFound("Application");
        }
        String from = application.getStatus();
        Set<String> allowed = TRANSITIONS.getOrDefault(from, Set.of());
        if (!allowed.contains(request.status())) {
            throw invalidTransition(from, request.status());
        }
        application.setStatus(request.status());
        applications.save(application);
        events.save(new ApplicationEvent(application.getId(), from,
            request.status(), userId, blankToNull(request.notePrivate())));
        notifications.notify(application.getApplicantId(),
            "application_update", userId, "application",
            application.getId());
        return response(application);
    }

    private ApplicationResponse response(Application application) {
        return responses(List.of(application)).get(0);
    }

    private List<ApplicationResponse> responses(
            List<Application> applicationList) {
        if (applicationList.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = applicationList.stream()
            .map(Application::getId).toList();
        Map<UUID, List<AnswerResponse>> answersByApp = answers
            .findByIdApplicationIdIn(ids).stream()
            .collect(Collectors.groupingBy(
                answer -> answer.getId().getApplicationId(),
                Collectors.mapping(AnswerResponse::from,
                    Collectors.toList())));
        Map<UUID, List<EventResponse>> eventsByApp = events
            .findByApplicationIdInOrderByCreatedAtAsc(ids).stream()
            .collect(Collectors.groupingBy(
                ApplicationEvent::getApplicationId,
                Collectors.mapping(EventResponse::from,
                    Collectors.toList())));
        return applicationList.stream().map(app -> new ApplicationResponse(
            app.getId(), app.getJobId(), app.getApplicantId(),
            app.getResumeId(), app.getCoverNote(), app.getStatus(),
            app.getCreatedAt(),
            answersByApp.getOrDefault(app.getId(), List.of()),
            eventsByApp.getOrDefault(app.getId(), List.of()))).toList();
    }

    private ApiException invalidTransition(String from, String to) {
        return new ApiException(HttpStatus.CONFLICT, "invalid_transition",
            "An application in " + from + " cannot move to " + to + ".");
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
