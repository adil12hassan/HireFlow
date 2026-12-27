package tech.arqyon.hireflow.content;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.content.ContentDtos.MySavesResponse;
import tech.arqyon.hireflow.content.ContentDtos.SaveRequest;
import tech.arqyon.hireflow.content.ContentDtos.SaveResponse;
import tech.arqyon.hireflow.content.SaveService.SaveResult;

/** Saved posts and jobs. Saving twice: 201 first, 200 after. */
@RestController
public class SaveController {

    private final SaveService service;

    public SaveController(SaveService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/saves")
    ResponseEntity<SaveResponse> save(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SaveRequest request) {
        SaveResult result = service.save(userId(jwt), request);
        return ResponseEntity
            .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
            .body(result.save());
    }

    @DeleteMapping("/api/v1/saves/post/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unsavePost(@AuthenticationPrincipal Jwt jwt,
                    @PathVariable UUID id) {
        service.unsavePost(userId(jwt), id);
    }

    @DeleteMapping("/api/v1/saves/job/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unsaveJob(@AuthenticationPrincipal Jwt jwt,
                   @PathVariable UUID id) {
        service.unsaveJob(userId(jwt), id);
    }

    @GetMapping("/api/v1/me/saves")
    MySavesResponse mySaves(@AuthenticationPrincipal Jwt jwt) {
        return service.mySaves(userId(jwt));
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
