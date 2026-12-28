package tech.arqyon.hireflow.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.common.ApiException;

/**
 * Website auth endpoints. Login, email confirmation and password
 * reset set HttpOnly cookies; the response body never contains
 * tokens. Signup, forgot-password and resend always answer with the
 * same generic status so nobody can probe which emails are
 * registered. Mobile apps use their own secure token storage
 * against Supabase Auth directly.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    public record SignupRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 200) String password,
            @Size(max = 100) String fullName) {
    }

    public record ConfirmRequest(
            @NotBlank String tokenHash,
            @NotBlank @Pattern(regexp = "signup|email") String type) {
    }

    public record ForgotRequest(
            @Email @NotBlank String email) {
    }

    public record ResetRequest(
            @NotBlank String tokenHash,
            @NotBlank @Size(min = 8, max = 200) String newPassword) {
    }

    public record ResendRequest(
            @Email @NotBlank String email) {
    }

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

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, String> signup(@Valid @RequestBody SignupRequest request) {
        supabase.signUp(request.email(), request.password(),
            request.fullName());
        return Map.of("status", "verification_sent");
    }

    @PostMapping("/confirm")
    Map<String, String> confirm(
            @Valid @RequestBody ConfirmRequest request,
            HttpServletResponse response) {
        SupabaseAuthClient.AuthTokens tokens =
            supabase.confirmEmail(request.tokenHash(), request.type());
        cookies.write(response, tokens);
        return Map.of("status", "signed_in");
    }

    @PostMapping("/forgot")
    Map<String, String> forgot(@Valid @RequestBody ForgotRequest request) {
        supabase.forgotPassword(request.email());
        return Map.of("status", "reset_sent");
    }

    @PostMapping("/reset")
    Map<String, String> reset(
            @Valid @RequestBody ResetRequest request,
            HttpServletResponse response) {
        SupabaseAuthClient.AuthTokens tokens =
            supabase.resetPassword(request.tokenHash(),
                request.newPassword());
        cookies.write(response, tokens);
        return Map.of("status", "signed_in");
    }

    @PostMapping("/resend")
    Map<String, String> resend(@Valid @RequestBody ResendRequest request) {
        supabase.resendVerification(request.email());
        return Map.of("status", "verification_sent");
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
        SupabaseAuthClient.AuthTokens tokens;
        try {
            tokens = supabase.refresh(refreshToken);
        } catch (ApiException ex) {
            if (ex.status() == HttpStatus.UNAUTHORIZED) {
                throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "session_expired", "Please sign in again.");
            }
            throw ex;
        }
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
