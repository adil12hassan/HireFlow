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
            "http://localhost:3000", false);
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
    void expectedEmailRejectionsStayGeneric() {
        server.expect(requestTo(startsWith(BASE + "/signup")))
            .andRespond(withStatus(HttpStatus.valueOf(422))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"user_already_exists\"}"));
        server.expect(requestTo(startsWith(BASE + "/recover")))
            .andExpect(queryParam("redirect_to",
                "http://localhost:3000/auth/reset"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"validation_failed\"}"));
        server.expect(requestTo(startsWith(BASE + "/resend")))
            .andExpect(jsonPath("$.type").value("signup"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"validation_failed\"}"));

        // Anti-enumeration: expected rejections may not throw.
        client.signUp("adil@example.com", "long-enough-password", null);
        client.forgotPassword("adil@example.com");
        client.resendVerification("adil@example.com");

        server.verify();
    }

    @Test
    void emailProviderFailureSaysEmailCouldNotBeDelivered() {
        server.expect(requestTo(startsWith(BASE + "/signup")))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"unexpected_failure\"}"));

        assertThatThrownBy(() -> client.signUp(
                "adil@example.com", "long-enough-password", null))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(api.code()).isEqualTo("auth_unavailable");
                assertThat(api.getMessage()).contains(
                    "email could not be delivered")
                    .contains("Kindly try again");
            });
        server.verify();
    }

    @Test
    void emailRateLimitIsHonestRateLimited() {
        server.expect(requestTo(startsWith(BASE + "/recover")))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"over_email_send_rate_limit\"}"));

        assertThatThrownBy(
                () -> client.forgotPassword("adil@example.com"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                assertThat(api.code()).isEqualTo("rate_limited");
                assertThat(api.getMessage()).contains(
                    "email could not be delivered");
            });
        server.verify();
    }

    @Test
    void emailBadApiKeyIsUnavailableNotSuccess() {
        server.expect(requestTo(startsWith(BASE + "/resend")))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Invalid API key\"}"));

        assertThatThrownBy(
                () -> client.resendVerification("adil@example.com"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(api.code()).isEqualTo("auth_unavailable");
            });
        server.verify();
    }

    @Test
    void emailMissingEndpointIsUnavailable() {
        server.expect(requestTo(startsWith(BASE + "/signup")))
            .andRespond(withStatus(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}"));

        assertThatThrownBy(() -> client.signUp(
                "adil@example.com", "long-enough-password", null))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).status())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        server.verify();
    }

    @Test
    void confirmInvalidTokenIsGenericBadRequest() {
        server.expect(requestTo(BASE + "/verify"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.type").value("email"))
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
    void confirmSignupTypeIsNormalizedToEmailForSupabase() {
        server.expect(requestTo(BASE + "/verify"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.type").value("email"))
            .andExpect(jsonPath("$.token_hash").value("token-hash"))
            .andRespond(withSuccess(TOKENS_JSON, MediaType.APPLICATION_JSON));

        AuthTokens tokens = client.confirmEmail("token-hash", "signup");

        assertThat(tokens.accessToken()).isEqualTo("access-1");
        server.verify();
    }

    @Test
    void confirmMagicLinkTypePassesThroughToSupabase() {
        server.expect(requestTo(BASE + "/verify"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.type").value("magiclink"))
            .andExpect(jsonPath("$.token_hash").value("token-hash"))
            .andRespond(withSuccess(TOKENS_JSON, MediaType.APPLICATION_JSON));

        AuthTokens tokens = client.confirmEmail("token-hash", "magiclink");

        assertThat(tokens.accessToken()).isEqualTo("access-1");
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

    @Test
    void loginUnverifiedEmailAsksToVerifyFirst() {
        server.expect(requestTo(startsWith(BASE + "/token")))
            .andExpect(queryParam("grant_type", "password"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"email_not_confirmed\"}"));

        assertThatThrownBy(
                () -> client.login("adil@example.com", "right-password"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(api.code()).isEqualTo("email_not_confirmed");
                assertThat(api.getMessage())
                    .contains("verify your email first");
            });
        server.verify();
    }

    @Test
    void loginProviderFailureIsNotWrongPassword() {
        server.expect(requestTo(startsWith(BASE + "/token")))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"unexpected_failure\"}"));

        assertThatThrownBy(
                () -> client.login("adil@example.com", "any-password"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(api.code()).isEqualTo("auth_unavailable");
            });
        server.verify();
    }

    @Test
    void loginBadApiKeyIsUnavailable() {
        server.expect(requestTo(startsWith(BASE + "/token")))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Invalid API key\"}"));

        assertThatThrownBy(
                () -> client.login("adil@example.com", "any-password"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("auth_unavailable"));
        server.verify();
    }

    @Test
    void loginRateLimitIsRateLimited() {
        server.expect(requestTo(startsWith(BASE + "/token")))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"over_request_rate_limit\"}"));

        assertThatThrownBy(
                () -> client.login("adil@example.com", "any-password"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                assertThat(api.code()).isEqualTo("rate_limited");
            });
        server.verify();
    }

    @Test
    void refreshProviderFailureIsUnavailable() {
        server.expect(requestTo(startsWith(BASE + "/token")))
            .andExpect(queryParam("grant_type", "refresh_token"))
            .andRespond(withStatus(HttpStatus.BAD_GATEWAY)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}"));

        assertThatThrownBy(() -> client.refresh("refresh-1"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).status())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        server.verify();
    }

    @Test
    void confirmProviderFailureIsNotInvalidLink() {
        server.expect(requestTo(BASE + "/verify"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error_code\":\"unexpected_failure\"}"));

        assertThatThrownBy(() -> client.confirmEmail("hash", "signup"))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status())
                    .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(api.code()).isEqualTo("auth_unavailable");
            });
        server.verify();
    }

    @Test
    void logoutProviderFailureNeverThrows() {
        server.expect(requestTo(BASE + "/logout"))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}"));

        client.logout("access-1");

        server.verify();
    }
}
