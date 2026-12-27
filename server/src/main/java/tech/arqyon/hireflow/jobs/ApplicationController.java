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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.jobs.ApplicationDtos.ApplicationResponse;
import tech.arqyon.hireflow.jobs.ApplicationDtos.ApplyRequest;
import tech.arqyon.hireflow.jobs.ApplicationDtos.StatusRequest;

/** Applying, tracking true status, and the employer pipeline. */
@RestController
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/jobs/{id}/applications")
    @ResponseStatus(HttpStatus.CREATED)
    ApplicationResponse apply(@AuthenticationPrincipal Jwt jwt,
                              @PathVariable UUID id,
                              @Valid @RequestBody ApplyRequest request) {
        return service.apply(userId(jwt), id, request);
    }

    @GetMapping("/api/v1/me/applications")
    List<ApplicationResponse> myApplications(
            @AuthenticationPrincipal Jwt jwt) {
        return service.myApplications(userId(jwt));
    }

    @PostMapping("/api/v1/me/applications/{id}/withdraw")
    ApplicationResponse withdraw(@AuthenticationPrincipal Jwt jwt,
                                 @PathVariable UUID id) {
        return service.withdraw(userId(jwt), id);
    }

    @GetMapping("/api/v1/jobs/{id}/applications")
    List<ApplicationResponse> pipeline(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam(required = false) String status) {
        return service.pipeline(userId(jwt), id, status);
    }

    @PatchMapping("/api/v1/applications/{id}/status")
    ApplicationResponse changeStatus(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody StatusRequest request) {
        return service.changeStatus(userId(jwt), id, request);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
