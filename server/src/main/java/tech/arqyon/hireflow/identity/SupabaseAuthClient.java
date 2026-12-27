package tech.arqyon.hireflow.identity;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tech.arqyon.hireflow.common.ApiException;

/**
 * Talks to Supabase Auth. Passwords pass through once over TLS and are
 * never stored or logged here. Tokens return to the caller, which puts
 * them in HttpOnly cookies for the website.
 */
@Component
public class SupabaseAuthClient {

    public record AuthTokens(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("expires_in") long expiresInSeconds) {
    }

    private final RestClient client;
    private final String serviceRoleKey;

    public SupabaseAuthClient(
            @Value("${hireflow.supabase.url}") String supabaseUrl,
            @Value("${hireflow.supabase.service-role-key}") String serviceRoleKey) {
        this.client = RestClient.builder()
            .baseUrl(supabaseUrl + "/auth/v1")
            .build();
        this.serviceRoleKey = serviceRoleKey;
    }

    public AuthTokens login(String email, String password) {
        return tokenRequest("password",
            Map.of("email", email, "password", password));
    }

    public AuthTokens refresh(String refreshToken) {
        return tokenRequest("refresh_token",
            Map.of("refresh_token", refreshToken));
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
            // Generic on purpose: never reveal whether the email exists.
            throw invalidCredentials();
        }
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED,
            "invalid_credentials", "Email or password is incorrect.");
    }
}
