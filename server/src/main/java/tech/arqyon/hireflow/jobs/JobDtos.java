package tech.arqyon.hireflow.jobs;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public final class JobDtos {

    private JobDtos() {
    }

    private static final String WORKPLACE = "onsite|hybrid|remote";
    private static final String JOB_TYPE =
        "full_time|part_time|contract|internship|freelance|temporary|volunteer";
    private static final String LEVEL =
        "internship|entry|associate|mid_senior|director|executive";
    private static final String QUESTION_KIND =
        "yes_no|text|number|single_choice";

    public record CreateJobRequest(
            UUID companyId,
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 10000) String description,
            @Size(max = 160) String location,
            @NotBlank @Pattern(regexp = WORKPLACE) String workplace,
            @NotBlank @Pattern(regexp = JOB_TYPE) String jobType,
            @Pattern(regexp = LEVEL) String level,
            @Min(0) Integer salaryMin,
            @Min(0) Integer salaryMax,
            @Pattern(regexp = "[A-Z]{3}") String currency,
            @Size(max = 300) String applyUrl) {
    }

    public record UpdateJobRequest(
            @Size(max = 160) String title,
            @Size(max = 10000) String description,
            @Size(max = 160) String location,
            @Pattern(regexp = WORKPLACE) String workplace,
            @Pattern(regexp = JOB_TYPE) String jobType,
            @Pattern(regexp = LEVEL) String level,
            @Min(0) Integer salaryMin,
            @Min(0) Integer salaryMax,
            @Pattern(regexp = "[A-Z]{3}") String currency,
            @Size(max = 300) String applyUrl) {
    }

    public record JobResponse(
            UUID id, UUID postedBy, UUID companyId, String title,
            String description, String location, String workplace,
            String jobType, String level, Integer salaryMin,
            Integer salaryMax, String currency, String applyUrl,
            String status, Instant publishedAt, Instant expiresAt,
            Instant lastReviewedAt, Instant createdAt) {

        static JobResponse from(Job j) {
            return new JobResponse(j.getId(), j.getPostedBy(),
                j.getCompanyId(), j.getTitle(), j.getDescription(),
                j.getLocation(), j.getWorkplace(), j.getJobType(),
                j.getLevel(), j.getSalaryMin(), j.getSalaryMax(),
                j.getCurrency(), j.getApplyUrl(), j.getStatus(),
                j.getPublishedAt(), j.getExpiresAt(), j.getLastReviewedAt(),
                j.getCreatedAt());
        }
    }

    public record JobPageResponse(
            List<JobResponse> items, int page, int size, long total) {
    }

    public record QuestionRequest(
            @NotBlank @Size(max = 300) String prompt,
            @NotBlank @Pattern(regexp = QUESTION_KIND) String kind,
            JsonNode options,
            boolean mustHave,
            JsonNode expected) {
    }

    public record QuestionsRequest(
            @NotNull @Size(max = 10)
            List<@Valid QuestionRequest> questions) {
    }

    public record QuestionResponse(
            UUID id, UUID jobId, String prompt, String kind,
            JsonNode options, boolean mustHave, JsonNode expected,
            short position) {

        static QuestionResponse from(JobQuestion q) {
            return new QuestionResponse(q.getId(), q.getJobId(),
                q.getPrompt(), q.getKind(), JsonValues.toNode(q.getOptions()),
                q.isMustHave(), JsonValues.toNode(q.getExpected()),
                q.getPosition());
        }

        /** Public view hides the expected screening answer. */
        static QuestionResponse publicFrom(JobQuestion q) {
            return new QuestionResponse(q.getId(), q.getJobId(),
                q.getPrompt(), q.getKind(), JsonValues.toNode(q.getOptions()),
                q.isMustHave(), null, q.getPosition());
        }
    }
}
