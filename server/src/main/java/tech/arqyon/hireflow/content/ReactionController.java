package tech.arqyon.hireflow.content;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.content.ContentDtos.PageResponse;
import tech.arqyon.hireflow.content.ContentDtos.ReactionRequest;
import tech.arqyon.hireflow.content.ContentDtos.ReactionResponse;

/** Reactions on a post. */
@RestController
public class ReactionController {

    private final ReactionService service;

    public ReactionController(ReactionService service) {
        this.service = service;
    }

    @PutMapping("/api/v1/posts/{id}/reaction")
    ReactionResponse react(@AuthenticationPrincipal Jwt jwt,
                           @PathVariable UUID id,
                           @Valid @RequestBody ReactionRequest request) {
        return service.react(userId(jwt), id, request);
    }

    @DeleteMapping("/api/v1/posts/{id}/reaction")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal Jwt jwt,
                @PathVariable UUID id) {
        service.remove(userId(jwt), id);
    }

    @GetMapping("/api/v1/posts/{id}/reactions")
    PageResponse<ReactionResponse> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(userId(jwt), id, page, size);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
