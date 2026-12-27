package tech.arqyon.hireflow.messaging;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.messaging.MessagingDtos.MessageResponse;
import tech.arqyon.hireflow.messaging.MessagingDtos.PageResponse;
import tech.arqyon.hireflow.messaging.MessagingDtos.SendMessageRequest;

/** Messages inside a conversation. JWT subject only. */
@RestController
public class MessageController {

    private final MessageService service;

    public MessageController(MessageService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/conversations/{id}/messages")
    PageResponse<MessageResponse> list(@AuthenticationPrincipal Jwt jwt,
                                       @PathVariable UUID id,
                                       @RequestParam(defaultValue = "0")
                                       int page,
                                       @RequestParam(defaultValue = "20")
                                       int size) {
        return service.list(userId(jwt), id, page, size);
    }

    @PostMapping("/api/v1/conversations/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    MessageResponse send(@AuthenticationPrincipal Jwt jwt,
                         @PathVariable UUID id,
                         @Valid @RequestBody SendMessageRequest request) {
        return service.send(userId(jwt), id, request.body(),
            request.clientId());
    }

    @DeleteMapping("/api/v1/messages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt,
                @PathVariable UUID id) {
        service.delete(userId(jwt), id);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
