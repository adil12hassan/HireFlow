package tech.arqyon.hireflow.content;

import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.content.ContentDtos.CommentResponse;
import tech.arqyon.hireflow.content.ContentDtos.CreateCommentRequest;
import tech.arqyon.hireflow.content.ContentDtos.PageResponse;
import tech.arqyon.hireflow.content.ContentDtos.UpdateCommentRequest;

/** Comments on a post. */
@RestController
public class CommentController {

    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse create(@AuthenticationPrincipal Jwt jwt,
                           @PathVariable UUID id,
                           @Valid @RequestBody
                           CreateCommentRequest request) {
        return service.create(userId(jwt), id, request);
    }

    @GetMapping("/api/v1/posts/{id}/comments")
    PageResponse<CommentResponse> list(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(userId(jwt), id, page, size);
    }

    @GetMapping("/api/v1/public/posts/{id}/comments")
    PageResponse<CommentResponse> listPublic(@PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listPublic(id, page, size);
    }

    @PatchMapping("/api/v1/comments/{id}")
    CommentResponse update(@AuthenticationPrincipal Jwt jwt,
                           @PathVariable UUID id,
                           @Valid @RequestBody
                           UpdateCommentRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @DeleteMapping("/api/v1/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt,
                @PathVariable UUID id) {
        service.delete(userId(jwt), id);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
