package tech.arqyon.hireflow.jobs;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.jobs.JobDtos.CreateJobRequest;
import tech.arqyon.hireflow.jobs.JobDtos.JobPageResponse;
import tech.arqyon.hireflow.jobs.JobDtos.JobResponse;
import tech.arqyon.hireflow.jobs.JobDtos.QuestionResponse;
import tech.arqyon.hireflow.jobs.JobDtos.QuestionsRequest;
import tech.arqyon.hireflow.jobs.JobDtos.UpdateJobRequest;

/** Job posting and public search. Ownership from the JWT subject. */
@RestController
public class JobController {

    private final JobService service;

    public JobController(JobService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/jobs")
    @ResponseStatus(HttpStatus.CREATED)
    JobResponse create(@AuthenticationPrincipal Jwt jwt,
                       @Valid @RequestBody CreateJobRequest request) {
        return service.create(userId(jwt), request);
    }

    @GetMapping("/api/v1/public/jobs")
    JobPageResponse searchPublic(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workplace,
            @RequestParam(required = false) String jobType,
            @RequestParam(required = false) String level,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.searchPublic(q, location, workplace, jobType, level,
            page, size);
    }

    @GetMapping("/api/v1/public/jobs/{id}")
    JobResponse publicJob(@PathVariable UUID id) {
        return service.publicJob(id);
    }

    @GetMapping("/api/v1/me/jobs")
    List<JobResponse> myJobs(@AuthenticationPrincipal Jwt jwt) {
        return service.myJobs(userId(jwt));
    }

    @GetMapping("/api/v1/me/jobs/{id}")
    JobResponse myJob(@AuthenticationPrincipal Jwt jwt,
                      @PathVariable UUID id) {
        return service.myJob(userId(jwt), id);
    }

    @PatchMapping("/api/v1/jobs/{id}")
    JobResponse update(@AuthenticationPrincipal Jwt jwt,
                       @PathVariable UUID id,
                       @Valid @RequestBody UpdateJobRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @PostMapping("/api/v1/jobs/{id}/publish")
    JobResponse publish(@AuthenticationPrincipal Jwt jwt,
                        @PathVariable UUID id) {
        return service.publish(userId(jwt), id);
    }

    @PostMapping("/api/v1/jobs/{id}/pause")
    JobResponse pause(@AuthenticationPrincipal Jwt jwt,
                      @PathVariable UUID id) {
        return service.pause(userId(jwt), id);
    }

    @PostMapping("/api/v1/jobs/{id}/close")
    JobResponse close(@AuthenticationPrincipal Jwt jwt,
                      @PathVariable UUID id) {
        return service.close(userId(jwt), id);
    }

    @PostMapping("/api/v1/jobs/{id}/review")
    JobResponse review(@AuthenticationPrincipal Jwt jwt,
                       @PathVariable UUID id) {
        return service.review(userId(jwt), id);
    }

    @PutMapping("/api/v1/jobs/{id}/questions")
    List<QuestionResponse> replaceQuestions(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody QuestionsRequest request) {
        return service.replaceQuestions(userId(jwt), id, request);
    }

    @GetMapping("/api/v1/public/jobs/{id}/questions")
    List<QuestionResponse> publicQuestions(@PathVariable UUID id) {
        return service.publicQuestions(id);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
