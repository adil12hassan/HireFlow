package tech.arqyon.hireflow.notifications;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.notifications.NotificationDtos.JobAlertRequest;
import tech.arqyon.hireflow.notifications.NotificationDtos.JobAlertResponse;

/** Saved job alerts. The scheduled runner is a later section. */
@RestController
public class JobAlertController {

    private final JobAlertService service;

    public JobAlertController(JobAlertService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/me/job-alerts")
    @ResponseStatus(HttpStatus.CREATED)
    JobAlertResponse create(@AuthenticationPrincipal Jwt jwt,
                            @Valid @RequestBody JobAlertRequest request) {
        return service.create(userId(jwt), request);
    }

    @GetMapping("/api/v1/me/job-alerts")
    List<JobAlertResponse> myAlerts(@AuthenticationPrincipal Jwt jwt) {
        return service.myAlerts(userId(jwt));
    }

    @PatchMapping("/api/v1/me/job-alerts/{id}")
    JobAlertResponse update(@AuthenticationPrincipal Jwt jwt,
                            @PathVariable UUID id,
                            @Valid @RequestBody JobAlertRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @DeleteMapping("/api/v1/me/job-alerts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt,
                @PathVariable UUID id) {
        service.delete(userId(jwt), id);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
