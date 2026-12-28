package tech.arqyon.hireflow.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.SupabaseAuthClient.AuthTokens;

class SupabaseAuthClientTest {

    private static final String BASE = "https://example.supabase.co/auth/v1";
    private static final String TOKENS_JSON = """
        {"access_token":"access-1","refresh_token":"refresh-1",
         "expires_in":3600,"token_type":"bearer"}""";

    private MockRestServiceServer server;
    private SupabaseAuthClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new SupabaseAuthClient(builder,
            "https://example.supabase.co", "test-key",
            "http://localhost:3000");
    }

    @Test
    void signupSendsMetadataAndConfirmRedirect() {
        server.expect(requestTo(startsWith(BASE + "/signup")))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("apikey", "test-key"))
            .andExpect(queryParam("redirect_to",
                "http://localhost:3000/auth/confirm"))
            .andExpect(jsonPath("$.email").value("adil@example.com"))
            .andExpect(jsonPath("$.data.full_name")
                .value("Syed Adil Hassan"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.signUp("adil@example.com", "long-enough-password",
            "Syed Adil Hassan");

        server.verify();
    }

    @Test
    void signupForgotAndResendSwallowSupabaseErrors() {
        server.expect(requestTo(startsWith(BASE + "/signup")))
            .andRespond(withStatus(HttpStatus.valueOf(422))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"user_already_exists\"}"));
        server.expect(requestTo(startsWith(BASE + "/recover")))
            .andExpect(queryParam("redirect_to",
                "http://localhost:3000/auth/reset"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"email_not_found\"}"));
        server.expect(requestTo(startsWith(BASE + "/resend")))
            .andExpect(jsonPath("$.type").value("signup"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"over_email_send_rate_limit\"}"));

        // Anti-enumeration: none of these may throw to the caller.
        client.signUp("adil@example.com", "long-enough-password", null);
        client.forgotPassword("adil@example.com");
        client.resendVerification("adil@example.com");

        server.verify();
    }

    @Test
    void signupGatewayTimeoutReturnsSafeUnavailableError() {
        server.expect(requestTo(startsWith(BASE + "/signup")))
            .andRespond(withStatus(HttpStatus.GATEWAY_TIMEOUT)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Gateway Timeout\"}"));

        assertThatThrownBy(() -> client.signUp(
                "test@example.com", "long-enough-password", "Test User"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(api.code()).isEqualTo("auth_unavailable");
            });

        server.verify();
    }

    @Test
    void signupNetworkFailureReturnsSafeUnavailableError() {
        server.expect(requestTo(startsWith(BASE + "/signup")))
            .andRespond(withException(new IOException("connection reset")));

        assertThatThrownBy(() -> client.signUp(
                "test@example.com", "long-enough-password", "Test User"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(api.code()).isEqualTo("auth_unavailable");
            });

        server.verify();
    }

    @Test
    void resendProviderRateLimitReturnsSafeRateLimitError() {
        server.expect(requestTo(startsWith(BASE + "/resend")))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"over_email_send_rate_limit\"}"));

        assertThatThrownBy(() -> client.resendVerification("test@example.com"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                assertThat(api.code()).isEqualTo("rate_limited");
            });

        server.verify();
    }

    @Test
    void confirmInvalidTokenIsGenericBadRequest() {
        server.expect(requestTo(BASE + "/verify"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.type").value("signup"))
            .andExpect(jsonPath("$.token_hash").value("bad-hash"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"otp_expired\"}"));

        assertThatThrownBy(() -> client.confirmEmail("bad-hash", "signup"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(api.code()).isEqualTo("invalid_or_expired_link");
            });
        server.verify();
    }

    @Test
    void resetVerifiesRecoveryTokenThenUpdatesPassword() {
        server.expect(requestTo(BASE + "/verify"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.type").value("recovery"))
            .andExpect(jsonPath("$.token_hash").value("token-hash"))
            .andRespond(withSuccess(TOKENS_JSON, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/user"))
            .andExpect(method(HttpMethod.PUT))
            .andExpect(header("Authorization", "Bearer access-1"))
            .andExpect(content().json(
                "{\"password\":\"new-long-password\"}"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        AuthTokens tokens =
            client.resetPassword("token-hash", "new-long-password");

        assertThat(tokens.accessToken()).isEqualTo("access-1");
        server.verify();
    }

    @Test
    void loginGatewayTimeoutReturnsSafeUnavailableError() {
        server.expect(requestTo(startsWith(BASE + "/token")))
            .andExpect(queryParam("grant_type", "password"))
            .andRespond(withStatus(HttpStatus.GATEWAY_TIMEOUT)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Gateway Timeout\"}"));

        assertThatThrownBy(() -> client.login(
                "test@example.com", "test-password"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(api.code()).isEqualTo("auth_unavailable");
            });

        server.verify();
    }

    @Test
    void loginFailureStaysGenericInvalidCredentials() {
        server.expect(requestTo(startsWith(BASE + "/token")))
            .andExpect(queryParam("grant_type", "password"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"invalid_credentials\"}"));

        assertThatThrownBy(
                () -> client.login("adil@example.com", "wrong-password"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
                assertThat(api.code()).isEqualTo("invalid_credentials");
            });
        server.verify();
    }
}
