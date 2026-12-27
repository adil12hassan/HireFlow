package tech.arqyon.hireflow.moderation;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.moderation.ModerationDtos.ModerationActionRequest;
import tech.arqyon.hireflow.moderation.ModerationDtos.ModerationActionResponse;
import tech.arqyon.hireflow.moderation.ModerationDtos.ModerationReportResponse;
import tech.arqyon.hireflow.moderation.ModerationDtos.PageResponse;

/** Staff only. Non-staff callers receive 404 from the service. */
@RestController
public class ModerationController {

    private final ModerationService moderationService;

    public ModerationController(ModerationService moderationService) {
        this.moderationService = moderationService;
    }

    @GetMapping("/api/v1/moderation/reports")
    PageResponse<ModerationReportResponse> reports(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "open") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return moderationService.listReports(userId(jwt), status,
            page, size);
    }

    @PostMapping("/api/v1/moderation/reports/{id}/action")
    ModerationActionResponse act(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ModerationActionRequest request) {
        return moderationService.act(userId(jwt), id, request);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
