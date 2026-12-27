package tech.arqyon.hireflow.messaging;

import jakarta.validation.Valid;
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
import tech.arqyon.hireflow.messaging.MessagingDtos.ConversationResponse;
import tech.arqyon.hireflow.messaging.MessagingDtos.DirectConversationRequest;
import tech.arqyon.hireflow.messaging.MessagingDtos.GroupConversationRequest;
import tech.arqyon.hireflow.messaging.MessagingDtos.MuteRequest;
import tech.arqyon.hireflow.messaging.MessagingDtos.PageResponse;

/** Conversations. Ownership comes from the JWT subject. */
@RestController
public class ConversationController {

    private final ConversationService service;

    public ConversationController(ConversationService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/conversations/direct")
    @ResponseStatus(HttpStatus.CREATED)
    ConversationResponse direct(@AuthenticationPrincipal Jwt jwt,
                                @Valid @RequestBody
                                DirectConversationRequest request) {
        return service.direct(userId(jwt), request);
    }

    @PostMapping("/api/v1/conversations/group")
    @ResponseStatus(HttpStatus.CREATED)
    ConversationResponse group(@AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody
                               GroupConversationRequest request) {
        return service.group(userId(jwt), request);
    }

    @GetMapping("/api/v1/me/conversations")
    PageResponse<ConversationResponse> myConversations(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "inbox") String box,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.myConversations(userId(jwt), box, page, size);
    }

    @PostMapping("/api/v1/conversations/{id}/accept")
    ConversationResponse accept(@AuthenticationPrincipal Jwt jwt,
                                @PathVariable UUID id) {
        return service.accept(userId(jwt), id);
    }

    @PostMapping("/api/v1/conversations/{id}/decline")
    ConversationResponse decline(@AuthenticationPrincipal Jwt jwt,
                                 @PathVariable UUID id) {
        return service.decline(userId(jwt), id);
    }

    @PostMapping("/api/v1/conversations/{id}/read")
    ConversationResponse markRead(@AuthenticationPrincipal Jwt jwt,
                                  @PathVariable UUID id) {
        return service.markRead(userId(jwt), id);
    }

    @PatchMapping("/api/v1/conversations/{id}/mute")
    ConversationResponse mute(@AuthenticationPrincipal Jwt jwt,
                              @PathVariable UUID id,
                              @Valid @RequestBody MuteRequest request) {
        return service.mute(userId(jwt), id, request.muted());
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
