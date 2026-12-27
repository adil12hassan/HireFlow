package tech.arqyon.hireflow.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.common.ApiException;

/**
 * Website session endpoints. Login and refresh set HttpOnly cookies;
 * the response body never contains tokens. Mobile apps use their own
 * secure token storage against Supabase Auth directly.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    public record LoginRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(max = 200) String password) {
    }

    private final SupabaseAuthClient supabase;
    private final SessionCookies cookies;

    public AuthController(SupabaseAuthClient supabase, SessionCookies cookies) {
        this.supabase = supabase;
        this.cookies = cookies;
    }

    @PostMapping("/login")
    Map<String, String> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response) {
        SupabaseAuthClient.AuthTokens tokens =
            supabase.login(request.email(), request.password());
        cookies.write(response, tokens);
        return Map.of("status", "signed_in");
    }

    @PostMapping("/refresh")
    Map<String, String> refresh(
            HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = cookies.read(request, SessionCookies.REFRESH_COOKIE);
        if (refreshToken == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                "session_expired", "Please sign in again.");
        }
        SupabaseAuthClient.AuthTokens tokens = supabase.refresh(refreshToken);
        cookies.write(response, tokens);
        return Map.of("status", "signed_in");
    }

    @PostMapping("/logout")
    Map<String, String> logout(
            HttpServletRequest request, HttpServletResponse response) {
        String accessToken = cookies.read(request, SessionCookies.ACCESS_COOKIE);
        if (accessToken != null) {
            supabase.logout(accessToken);
        }
        cookies.clear(response);
        return Map.of("status", "signed_out");
    }
}
