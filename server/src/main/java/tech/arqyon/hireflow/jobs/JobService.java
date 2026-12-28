package tech.arqyon.hireflow.jobs;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.company.CompanyService;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.jobs.JobDtos.CreateJobRequest;
import tech.arqyon.hireflow.jobs.JobDtos.JobPageResponse;
import tech.arqyon.hireflow.jobs.JobDtos.JobResponse;
import tech.arqyon.hireflow.jobs.JobDtos.QuestionRequest;
import tech.arqyon.hireflow.jobs.JobDtos.QuestionResponse;
import tech.arqyon.hireflow.jobs.JobDtos.QuestionsRequest;
import tech.arqyon.hireflow.jobs.JobDtos.UpdateJobRequest;

/**
 * Job posting lifecycle. Jobs expire: publishing and reviewing set a
 * 30 day expiry and stamp last_reviewed_at, so stale jobs disappear
 * from public search instead of living forever.
 */
@Service
public class JobService {

    static final Duration LISTING_LIFE = Duration.ofDays(30);

    private final JobRepository jobs;
    private final JobQuestionRepository questions;
    private final ProfileRepository profiles;
    private final CompanyService companies;

    public JobService(JobRepository jobs,
                      JobQuestionRepository questions,
                      ProfileRepository profiles,
                      CompanyService companies) {
        this.jobs = jobs;
        this.questions = questions;
        this.profiles = profiles;
        this.companies = companies;
    }

    @Transactional
    public JobResponse create(UUID userId, CreateJobRequest request) {
        requireProfile(userId);
        checkSalary(request.salaryMin(), request.salaryMax(),
            request.currency());
        if (request.companyId() != null) {
            companies.requireCompany(request.companyId());
            companies.requireRole(userId, request.companyId(),
                Set.of(CompanyService.OWNER, CompanyService.EDITOR));
        }
        Job job = new Job(userId, request.companyId(),
            request.title().trim(), request.description().trim(),
            request.workplace(), request.jobType());
        job.setLocation(blankToNull(request.location()));
        job.setLevel(request.level());
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        job.setCurrency(request.currency());
        job.setApplyUrl(blankToNull(request.applyUrl()));
        return JobResponse.from(jobs.save(job));
    }

    @Transactional(readOnly = true)
    public JobPageResponse searchPublic(String q, String location,
                                        String workplace, String jobType,
                                        String level, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Page<Job> result = jobs.searchPublic(Instant.now(),
            blankToEmpty(q), blankToEmpty(location), blankToEmpty(workplace),
            blankToEmpty(jobType), blankToEmpty(level),
            PageRequest.of(safePage, safeSize));
        return new JobPageResponse(
            result.getContent().stream().map(JobResponse::from).toList(),
            safePage, safeSize, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public JobResponse publicJob(UUID id) {
        Job job = requireJob(id);
        if (!job.isOpenAndUnexpired(Instant.now())) {
            throw ApiException.notFound("Job");
        }
        return JobResponse.from(job);
    }

    @Transactional(readOnly = true)
    public List<JobResponse> myJobs(UUID userId) {
        requireProfile(userId);
        return jobs.findByPostedByOrderByCreatedAtDesc(userId).stream()
            .map(JobResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public JobResponse myJob(UUID userId, UUID id) {
        requireProfile(userId);
        Job job = requireJob(id);
        requireManageable(userId, job);
        return JobResponse.from(job);
    }

    @Transactional
    public JobResponse update(UUID userId, UUID id,
                              UpdateJobRequest request) {
        requireProfile(userId);
        Job job = requireJob(id);
        requireManageable(userId, job);
        Integer salaryMin = request.salaryMin() != null
            ? request.salaryMin() : job.getSalaryMin();
        Integer salaryMax = request.salaryMax() != null
            ? request.salaryMax() : job.getSalaryMax();
        String currency = request.currency() != null
            ? request.currency() : job.getCurrency();
        checkSalary(salaryMin, salaryMax, currency);
        if (request.title() != null && !request.title().isBlank()) {
            job.setTitle(request.title().trim());
        }
        if (request.description() != null
                && !request.description().isBlank()) {
            job.setDescription(request.description().trim());
        }
        if (request.location() != null) {
            job.setLocation(blankToNull(request.location()));
        }
        if (request.workplace() != null) {
            job.setWorkplace(request.workplace());
        }
        if (request.jobType() != null) {
            job.setJobType(request.jobType());
        }
        if (request.level() != null) {
            job.setLevel(request.level());
        }
        job.setSalaryMin(salaryMin);
        job.setSalaryMax(salaryMax);
        job.setCurrency(currency);
        if (request.applyUrl() != null) {
            job.setApplyUrl(blankToNull(request.applyUrl()));
        }
        return JobResponse.from(jobs.save(job));
    }

    @Transactional
    public JobResponse publish(UUID userId, UUID id) {
        Job job = manageableJob(userId, id);
        if (!Set.of("draft", "paused").contains(job.getStatus())) {
            throw invalidTransition(job.getStatus(), "open");
        }
        Instant now = Instant.now();
        job.setStatus("open");
        if (job.getPublishedAt() == null) {
            job.setPublishedAt(now);
        }
        if (job.getExpiresAt() == null
                || !job.getExpiresAt().isAfter(now)) {
            job.setExpiresAt(now.plus(LISTING_LIFE));
        }
        job.setLastReviewedAt(now);
        return JobResponse.from(jobs.save(job));
    }

    @Transactional
    public JobResponse pause(UUID userId, UUID id) {
        Job job = manageableJob(userId, id);
        if (!"open".equals(job.getStatus())) {
            throw invalidTransition(job.getStatus(), "paused");
        }
        job.setStatus("paused");
        return JobResponse.from(jobs.save(job));
    }

    @Transactional
    public JobResponse close(UUID userId, UUID id) {
        Job job = manageableJob(userId, id);
        if (!Set.of("draft", "open", "paused").contains(job.getStatus())) {
            throw invalidTransition(job.getStatus(), "closed");
        }
        job.setStatus("closed");
        return JobResponse.from(jobs.save(job));
    }

    /** Still hiring: refresh expiry and mark reviewed, back to open. */
    @Transactional
    public JobResponse review(UUID userId, UUID id) {
        Job job = manageableJob(userId, id);
        if (!Set.of("open", "paused").contains(job.getStatus())) {
            throw invalidTransition(job.getStatus(), "open");
        }
        Instant now = Instant.now();
        job.setStatus("open");
        job.setLastReviewedAt(now);
        job.setExpiresAt(now.plus(LISTING_LIFE));
        return JobResponse.from(jobs.save(job));
    }

    @Transactional
    public List<QuestionResponse> replaceQuestions(
            UUID userId, UUID id, QuestionsRequest request) {
        Job job = manageableJob(userId, id);
        for (QuestionRequest question : request.questions()) {
            if ("single_choice".equals(question.kind())
                    && (question.options() == null
                        || question.options().isNull()
                        || !question.options().isArray()
                        || question.options().isEmpty())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                    "invalid_question",
                    "Single choice questions need options.");
            }
        }
        questions.deleteByJobId(job.getId());
        questions.flush();
        List<QuestionResponse> result = new java.util.ArrayList<>();
        short position = 0;
        for (QuestionRequest question : request.questions()) {
            JobQuestion saved = questions.save(new JobQuestion(
                job.getId(), question.prompt().trim(), question.kind(),
                JsonValues.toText(question.options()), question.mustHave(),
                JsonValues.toText(question.expected()), position));
            result.add(QuestionResponse.from(saved));
            position++;
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> publicQuestions(UUID id) {
        Job job = requireJob(id);
        if (!job.isOpenAndUnexpired(Instant.now())) {
            throw ApiException.notFound("Job");
        }
        return questions.findByJobIdOrderByPositionAsc(id).stream()
            .map(QuestionResponse::publicFrom).toList();
    }

    public Job requireJob(UUID id) {
        return jobs.findById(id)
            .orElseThrow(() -> ApiException.notFound("Job"));
    }

    /**
     * Poster or company owner/editor may manage. Others get 403 when
     * the job is publicly visible, 404 when it is not.
     */
    public void requireManageable(UUID userId, Job job) {
        if (canManage(userId, job)) {
            return;
        }
        if (job.isOpenAndUnexpired(Instant.now())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "forbidden",
                "You do not have permission for this job.");
        }
        throw ApiException.notFound("Job");
    }

    public boolean canManage(UUID userId, Job job) {
        if (job.getPostedBy().equals(userId)) {
            return true;
        }
        return job.getCompanyId() != null
            && companies.roleOf(userId, job.getCompanyId())
                .filter(role -> Set.of(CompanyService.OWNER,
                    CompanyService.EDITOR).contains(role))
                .isPresent();
    }

    /** Pipeline viewers: managers plus company analysts. */
    public boolean canViewPipeline(UUID userId, Job job) {
        if (canManage(userId, job)) {
            return true;
        }
        return job.getCompanyId() != null
            && companies.roleOf(userId, job.getCompanyId())
                .filter(CompanyService.ANALYST::equals)
                .isPresent();
    }

    static void checkSalary(Integer salaryMin, Integer salaryMax,
                            String currency) {
        if (salaryMin != null && salaryMax != null
                && salaryMin > salaryMax) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_salary",
                "Minimum salary cannot be above maximum salary.");
        }
        if ((salaryMin != null || salaryMax != null)
                && (currency == null || currency.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_salary",
                "Currency is required when salary is given.");
        }
    }

    private Job manageableJob(UUID userId, UUID id) {
        requireProfile(userId);
        Job job = requireJob(id);
        requireManageable(userId, job);
        return job;
    }

    private ApiException invalidTransition(String from, String to) {
        return new ApiException(HttpStatus.CONFLICT, "invalid_transition",
            "A " + from + " job cannot move to " + to + ".");
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String blankToEmpty(String value) {
        return value == null || value.isBlank() ? "" : value.trim();
    }
}
