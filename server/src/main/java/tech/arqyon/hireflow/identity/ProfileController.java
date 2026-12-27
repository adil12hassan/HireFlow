package tech.arqyon.hireflow.identity;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.identity.ProfileDtos.CreateProfileRequest;
import tech.arqyon.hireflow.identity.ProfileDtos.ProfileResponse;
import tech.arqyon.hireflow.identity.ProfileDtos.UpdateProfileRequest;

/**
 * Identity endpoints. The Supabase JWT subject is the user id; clients
 * never send their own user id, so ownership cannot be spoofed.
 */
@RestController
public class ProfileController {

    private final ProfileService service;

    public ProfileController(ProfileService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/me")
    ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.me(userId(jwt));
    }

    @PostMapping("/api/v1/me/profile")
    @ResponseStatus(HttpStatus.CREATED)
    ProfileResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateProfileRequest request) {
        return service.create(userId(jwt), request);
    }

    @PatchMapping("/api/v1/me/profile")
    ProfileResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        return service.update(userId(jwt), request);
    }

    @GetMapping("/api/v1/public/profiles/{slug}")
    ProfileResponse publicProfile(@PathVariable String slug) {
        return service.publicProfile(slug);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
