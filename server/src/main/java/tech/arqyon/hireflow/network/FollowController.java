package tech.arqyon.hireflow.network;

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
import tech.arqyon.hireflow.network.NetworkDtos.FollowRequest;
import tech.arqyon.hireflow.network.NetworkDtos.FollowResponse;
import tech.arqyon.hireflow.network.NetworkDtos.FollowerCountResponse;
import tech.arqyon.hireflow.network.NetworkDtos.MyFollowsResponse;

/** Follows. Following twice is idempotent: 201 first, 200 after. */
@RestController
public class FollowController {

    private final FollowService service;

    public FollowController(FollowService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/follows")
    ResponseEntity<FollowResponse> follow(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody FollowRequest request) {
        FollowService.FollowResult result =
            service.follow(userId(jwt), request);
        return ResponseEntity
            .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
            .body(result.follow());
    }

    @DeleteMapping("/api/v1/follows/profile/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollowProfile(@AuthenticationPrincipal Jwt jwt,
                         @PathVariable UUID id) {
        service.unfollowProfile(userId(jwt), id);
    }

    @DeleteMapping("/api/v1/follows/company/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollowCompany(@AuthenticationPrincipal Jwt jwt,
                         @PathVariable UUID id) {
        service.unfollowCompany(userId(jwt), id);
    }

    @GetMapping("/api/v1/me/follows")
    MyFollowsResponse myFollows(@AuthenticationPrincipal Jwt jwt) {
        return service.myFollows(userId(jwt));
    }

    @GetMapping("/api/v1/public/profiles/{slug}/followers")
    FollowerCountResponse profileFollowers(@PathVariable String slug) {
        return service.profileFollowerCount(slug);
    }

    @GetMapping("/api/v1/public/companies/{slug}/followers")
    FollowerCountResponse companyFollowers(@PathVariable String slug) {
        return service.companyFollowerCount(slug);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
