package tech.arqyon.hireflow.identity;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tech.arqyon.hireflow.common.ApiException;

/**
 * Talks to Supabase Auth. Passwords pass through once over TLS and are
 * never stored or logged here. Tokens return to the caller, which puts
 * them in HttpOnly cookies for the website.
 *
 * Signup, forgot-password and resend never reveal whether an email is
 * registered: Supabase failures are logged by status and error code
 * only (never email, password, token or key) and the caller always
 * answers with the same generic response.
 */
@Component
public class SupabaseAuthClient {

    private static final Logger log =
        LoggerFactory.getLogger(SupabaseAuthClient.class);

    private static final Pattern ERROR_CODE = Pattern.compile(
        "\"(?:error_code|code)\"\\s*:\\s*\"([A-Za-z0-9_.-]{1,64})\"");

    public record AuthTokens(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("expires_in") long expiresInSeconds) {
    }

    private final RestClient client;
    private final String serviceRoleKey;
    private final String appBaseUrl;

    public SupabaseAuthClient(
            RestClient.Builder builder,
            @Value("${hireflow.supabase.url}") String supabaseUrl,
            @Value("${hireflow.supabase.service-role-key}")
            String serviceRoleKey,
            @Value("${hireflow.app.base-url:http://localhost:3000}")
            String appBaseUrl) {
        this.client = builder.baseUrl(supabaseUrl + "/auth/v1").build();
        this.serviceRoleKey = serviceRoleKey;
        this.appBaseUrl = appBaseUrl.endsWith("/")
            ? appBaseUrl.substring(0, appBaseUrl.length() - 1)
            : appBaseUrl;
    }

    public AuthTokens login(String email, String password) {
        return tokenRequest("password",
            Map.of("email", email, "password", password));
    }

    public AuthTokens refresh(String refreshToken) {
        return tokenRequest("refresh_token",
            Map.of("refresh_token", refreshToken));
    }

    /** Creates the account; Supabase emails the confirmation link. */
    public void signUp(String email, String password, String fullName) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("password", password);
        if (fullName != null && !fullName.isBlank()) {
            body.put("data", Map.of("full_name", fullName.trim()));
        }
        genericRequest("signup", () -> client.post()
            .uri(uri -> uri.path("/signup")
                .queryParam("redirect_to", appBaseUrl + "/auth/confirm")
                .build())
            .header("apikey", serviceRoleKey)
            .body(body)
            .retrieve()
            .toBodilessEntity());
    }

    /** Exchanges an email confirmation token hash for a session. */
    public AuthTokens confirmEmail(String tokenHash, String type) {
        return verify(tokenHash, type);
    }

    /** Asks Supabase to email a password-reset link. */
    public void forgotPassword(String email) {
        genericRequest("recover", () -> client.post()
            .uri(uri -> uri.path("/recover")
                .queryParam("redirect_to", appBaseUrl + "/auth/reset")
                .build())
            .header("apikey", serviceRoleKey)
            .body(Map.of("email", email))
            .retrieve()
            .toBodilessEntity());
    }

    /**
     * Verifies the recovery token, sets the new password with the
     * session it returns, and hands that session back for cookies.
     */
    public AuthTokens resetPassword(String tokenHash, String newPassword) {
        AuthTokens tokens = verify(tokenHash, "recovery");
        try {
            client.put()
                .uri("/user")
                .header("apikey", serviceRoleKey)
                .header("Authorization", "Bearer " + tokens.accessToken())
                .body(Map.of("password", newPassword))
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            logSupabaseFailure("update-password", ex);
            throw invalidOrExpiredLink();
        } catch (RestClientException ex) {
            log.warn("Supabase auth update-password unreachable");
            throw authUnavailable();
        }
        return tokens;
    }

    /** Re-sends the signup confirmation email. */
    public void resendVerification(String email) {
        genericRequest("resend", () -> client.post()
            .uri(uri -> uri.path("/resend")
                .queryParam("redirect_to", appBaseUrl + "/auth/confirm")
                .build())
            .header("apikey", serviceRoleKey)
            .body(Map.of("type", "signup", "email", email))
            .retrieve()
            .toBodilessEntity());
    }

    public void logout(String accessToken) {
        try {
            client.post()
                .uri("/logout")
                .header("apikey", serviceRoleKey)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientResponseException ignored) {
            // Cookies are cleared either way; a dead session needs no error.
        }
    }

    private AuthTokens verify(String tokenHash, String type) {
        try {
            AuthTokens tokens = client.post()
                .uri("/verify")
                .header("apikey", serviceRoleKey)
                .body(Map.of("type", type, "token_hash", tokenHash))
                .retrieve()
                .body(AuthTokens.class);
            if (tokens == null || tokens.accessToken() == null) {
                throw invalidOrExpiredLink();
            }
            return tokens;
        } catch (RestClientResponseException ex) {
            logSupabaseFailure("verify", ex);
            throw invalidOrExpiredLink();
        } catch (RestClientException ex) {
            log.warn("Supabase auth verify unreachable");
            throw authUnavailable();
        }
    }

    /**
     * Runs a request whose outcome must stay hidden from the caller
     * (anti-enumeration). Failures are logged by status and Supabase
     * error code only, then swallowed.
     */
    private void genericRequest(String operation, Runnable request) {
        try {
            request.run();
        } catch (RestClientResponseException ex) {
            logSupabaseFailure(operation, ex);
            if (ex.getStatusCode().value() == 429) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "rate_limited",
                    "Please wait before requesting another email.");
            }
            if (ex.getStatusCode().is5xxServerError()
                    || ex.getStatusCode().value() == 404) {
                throw authUnavailable();
            }
        } catch (RestClientException ex) {
            log.warn("Supabase auth {} unreachable", operation);
            throw authUnavailable();
        }
    }

    private AuthTokens tokenRequest(String grantType, Map<String, String> body) {
        try {
            AuthTokens tokens = client.post()
                .uri(uri -> uri.path("/token")
                    .queryParam("grant_type", grantType).build())
                .header("apikey", serviceRoleKey)
                .body(body)
                .retrieve()
                .body(AuthTokens.class);
            if (tokens == null || tokens.accessToken() == null) {
                throw invalidCredentials();
            }
            return tokens;
        } catch (RestClientResponseException ex) {
            logSupabaseFailure("token", ex);
            if (ex.getStatusCode().value() == 429) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "rate_limited", "Please wait before trying again.");
            }
            String code = providerErrorCode(ex);
            if (ex.getStatusCode().is5xxServerError()
                    || ex.getStatusCode().value() == 404
                    || Set.of("invalid_api_key", "bad_jwt").contains(code)) {
                throw authUnavailable();
            }
            // Credential failures stay generic for anti-enumeration.
            throw invalidCredentials();
        } catch (RestClientException ex) {
            log.warn("Supabase auth token request unreachable");
            throw authUnavailable();
        }
    }

    /** Logs only the HTTP status and Supabase error code, nothing else. */
    private void logSupabaseFailure(
            String operation, RestClientResponseException ex) {
        log.warn("Supabase auth {} failed: status={} code={}",
            operation, ex.getStatusCode().value(), providerErrorCode(ex));
    }

    private String providerErrorCode(RestClientResponseException ex) {
        String code = "unknown";
        String responseBody = ex.getResponseBodyAsString();
        if (responseBody != null) {
            Matcher matcher = ERROR_CODE.matcher(responseBody);
            if (matcher.find()) {
                code = matcher.group(1);
            }
        }
        return code;
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED,
            "invalid_credentials", "Email or password is incorrect.");
    }

    private ApiException invalidOrExpiredLink() {
        return new ApiException(HttpStatus.BAD_REQUEST,
            "invalid_or_expired_link",
            "This link is invalid or has expired. Request a new one.");
    }

    private ApiException authUnavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
            "auth_unavailable",
            "Authentication is temporarily unavailable. Try again shortly.");
    }
}
