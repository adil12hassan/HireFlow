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
import tech.arqyon.hireflow.content.ContentDtos.CreatePostRequest;
import tech.arqyon.hireflow.content.ContentDtos.PageResponse;
import tech.arqyon.hireflow.content.ContentDtos.PostResponse;
import tech.arqyon.hireflow.content.ContentDtos.UpdatePostRequest;

/** Posts and feed. Ownership comes from the JWT subject. */
@RestController
public class PostController {

    private final PostService service;

    public PostController(PostService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/posts")
    @ResponseStatus(HttpStatus.CREATED)
    PostResponse create(@AuthenticationPrincipal Jwt jwt,
                        @Valid @RequestBody CreatePostRequest request) {
        return service.create(userId(jwt), request);
    }

    @GetMapping("/api/v1/feed")
    PageResponse<PostResponse> feed(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.feed(userId(jwt), page, size);
    }

    @GetMapping("/api/v1/posts/{id}")
    PostResponse get(@AuthenticationPrincipal Jwt jwt,
                     @PathVariable UUID id) {
        return service.get(userId(jwt), id);
    }

    @GetMapping("/api/v1/public/posts/{id}")
    PostResponse getPublic(@PathVariable UUID id) {
        return service.getPublic(id);
    }

    @GetMapping("/api/v1/me/posts")
    PageResponse<PostResponse> myPosts(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.myPosts(userId(jwt), page, size);
    }

    @GetMapping("/api/v1/public/profiles/{slug}/posts")
    PageResponse<PostResponse> publicProfilePosts(
            @PathVariable String slug,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.publicProfilePosts(slug, page, size);
    }

    @GetMapping("/api/v1/public/companies/{slug}/posts")
    PageResponse<PostResponse> publicCompanyPosts(
            @PathVariable String slug,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.publicCompanyPosts(slug, page, size);
    }

    @PatchMapping("/api/v1/posts/{id}")
    PostResponse update(@AuthenticationPrincipal Jwt jwt,
                        @PathVariable UUID id,
                        @Valid @RequestBody UpdatePostRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @DeleteMapping("/api/v1/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt,
                @PathVariable UUID id) {
        service.delete(userId(jwt), id);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
