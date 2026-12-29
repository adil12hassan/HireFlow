package tech.arqyon.hireflow.identity;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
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
 * registered: expected provider rejections (for example an address
 * that is already registered) stay hidden behind the same generic
 * success response. Provider failures are different: a rate limit,
 * a provider or configuration error, or an unreachable provider
 * means no email was accepted for sending, so those surface as
 * 429 rate_limited or 503 auth_unavailable with a message saying
 * the email could not be delivered. Success only means the
 * provider accepted the email request; inbox delivery is never
 * claimed as proven. Failures are logged by status and error code
 * only, never email, password, token or key.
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

    @Autowired
    public SupabaseAuthClient(
            RestClient.Builder builder,
            @Value("${hireflow.supabase.url}") String supabaseUrl,
            @Value("${hireflow.supabase.service-role-key}")
            String serviceRoleKey,
            @Value("${hireflow.app.base-url:http://localhost:3000}")
            String appBaseUrl) {
        this(builder, supabaseUrl, serviceRoleKey, appBaseUrl, true);
    }

    /**
     * Test constructor: MockRestServiceServer binds its own request
     * factory to the builder, so tests skip the timeout factory
     * instead of replacing the mock.
     */
    SupabaseAuthClient(
            RestClient.Builder builder,
            String supabaseUrl,
            String serviceRoleKey,
            String appBaseUrl,
            boolean applyTimeouts) {
        if (applyTimeouts) {
            SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(5));
            factory.setReadTimeout(Duration.ofSeconds(10));
            builder.requestFactory(factory);
        }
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
        // GoTrue /verify expects type "email" for a signup
        // confirmation token hash; "signup" is the template/resend
        // name and is rejected as an invalid token. Clients may
        // send either, so normalize here. Magic link tokens keep
        // their own type "magiclink" and pass through unchanged.
        return verify(tokenHash, "signup".equals(type) ? "email" : type);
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
            throw providerFailureOr(ex, invalidOrExpiredLink(), false);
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
        } catch (RestClientResponseException ex) {
            // Cookies are cleared either way; a dead session or a
            // provider failure must never block local sign-out.
            logSupabaseFailure("logout", ex);
        } catch (RestClientException ex) {
            log.warn("Supabase auth logout unreachable");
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
            throw providerFailureOr(ex, invalidOrExpiredLink(), false);
        } catch (RestClientException ex) {
            log.warn("Supabase auth verify unreachable");
            throw authUnavailable();
        }
    }

    /**
     * Runs an email request whose account outcome must stay hidden
     * from the caller (anti-enumeration). Expected provider
     * rejections are logged by status and Supabase error code only,
     * then swallowed behind the generic success response. Provider
     * failures (rate limit, provider or configuration error) and
     * an unreachable provider mean the email was not accepted for
     * sending, so they surface honestly instead of looking sent.
     */
    private void genericRequest(String operation, Runnable request) {
        try {
            request.run();
        } catch (RestClientResponseException ex) {
            logSupabaseFailure(operation, ex);
            ApiException failure = providerFailure(ex, true);
            if (failure != null) {
                throw failure;
            }
        } catch (RestClientException ex) {
            log.warn("Supabase auth {} unreachable", operation);
            throw emailUnavailable();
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
            // An unverified account with the right password gets a
            // clear next step instead of a wrong-password dead end.
            // GoTrue only returns this after the password matched,
            // so it does not help probe which emails exist.
            if ("password".equals(grantType)
                    && "email_not_confirmed".equals(errorCode(ex))) {
                throw emailNotConfirmed();
            }
            // Credential failures stay generic so nobody can probe
            // which emails exist; provider failures are not the
            // user's password and must not look like one.
            throw providerFailureOr(ex, invalidCredentials(), false);
        } catch (RestClientException ex) {
            log.warn("Supabase auth token unreachable");
            throw authUnavailable();
        }
    }

    /**
     * Maps a provider HTTP failure to the honest client error, or
     * returns null when the rejection is an expected account-level
     * answer (wrong password, already registered, expired link)
     * that the caller handles generically. Rate limits answer 429;
     * provider, configuration (missing endpoint, invalid API key)
     * and 5xx failures answer 503. Email operations say plainly
     * that the email could not be delivered.
     */
    private ApiException providerFailure(
            RestClientResponseException ex, boolean emailOperation) {
        int status = ex.getStatusCode().value();
        String code = errorCode(ex);
        if (status == 429 || code.contains("rate_limit")) {
            return emailOperation ? emailRateLimited() : rateLimited();
        }
        if (status >= 500 || status == 404 || isApiKeyFailure(ex, code)) {
            return emailOperation ? emailUnavailable() : authUnavailable();
        }
        return null;
    }

    private ApiException providerFailureOr(
            RestClientResponseException ex,
            ApiException expected,
            boolean emailOperation) {
        ApiException failure = providerFailure(ex, emailOperation);
        return failure != null ? failure : expected;
    }

    private boolean isApiKeyFailure(
            RestClientResponseException ex, String code) {
        if (code.contains("api_key") || code.contains("apikey")) {
            return true;
        }
        String body = ex.getResponseBodyAsString();
        if (body == null) {
            return false;
        }
        String lower = body.toLowerCase();
        return lower.contains("invalid api key")
            || lower.contains("no api key");
    }

    private String errorCode(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (body != null) {
            Matcher matcher = ERROR_CODE.matcher(body);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "unknown";
    }

    /** Logs only the HTTP status and Supabase error code, nothing else. */
    private void logSupabaseFailure(
            String operation, RestClientResponseException ex) {
        log.warn("Supabase auth {} failed: status={} code={}",
            operation, ex.getStatusCode().value(), errorCode(ex));
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED,
            "invalid_credentials", "Email or password is incorrect.");
    }

    private ApiException emailNotConfirmed() {
        return new ApiException(HttpStatus.FORBIDDEN,
            "email_not_confirmed",
            "Please verify your email first. We can send you a "
                + "new verification link.");
    }

    private ApiException invalidOrExpiredLink() {
        return new ApiException(HttpStatus.BAD_REQUEST,
            "invalid_or_expired_link",
            "This link is invalid or has expired. Request a new one.");
    }

    private ApiException authUnavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
            "auth_unavailable",
            "Authentication is temporarily unavailable. "
                + "Kindly try again shortly.");
    }

    private ApiException emailUnavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
            "auth_unavailable",
            "Your email could not be delivered. Kindly try again.");
    }

    private ApiException rateLimited() {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS,
            "rate_limited",
            "Too many requests. Kindly wait a few minutes "
                + "and try again.");
    }

    private ApiException emailRateLimited() {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS,
            "rate_limited",
            "Your email could not be delivered right now because "
                + "too many requests were made. Kindly wait a few "
                + "minutes and try again.");
    }
}
