package tech.arqyon.hireflow.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.AuthController.ConfirmRequest;
import tech.arqyon.hireflow.identity.AuthController.ForgotRequest;
import tech.arqyon.hireflow.identity.AuthController.ResetRequest;
import tech.arqyon.hireflow.identity.AuthController.ResendRequest;
import tech.arqyon.hireflow.identity.AuthController.SignupRequest;
import tech.arqyon.hireflow.identity.SupabaseAuthClient.AuthTokens;

class AuthControllerTest {

    private final SupabaseAuthClient supabase = mock(SupabaseAuthClient.class);
    private final AuthController controller =
        new AuthController(supabase, new SessionCookies(false, "Lax"));
    private final Validator validator =
        Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectedRefreshCookieUsesSessionExpiredCode() {
        when(supabase.refresh("bad-refresh"))
            .thenThrow(new ApiException(HttpStatus.UNAUTHORIZED,
                "invalid_credentials", "Email or password is incorrect."));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("hf_refresh", "bad-refresh"));

        assertThatThrownBy(() -> controller.refresh(
                request, new MockHttpServletResponse()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
                assertThat(api.code()).isEqualTo("session_expired");
            });
    }

    @Test
    void signupAlwaysAnswersVerificationSent() {
        Map<String, Object> body = controller.signup(new SignupRequest(
            "adil@example.com", "long-enough-password", "Syed Adil Hassan"));

        assertThat(body).containsEntry("success", true)
            .containsEntry("status", "verification_sent");
        verify(supabase).signUp(
            "adil@example.com", "long-enough-password", "Syed Adil Hassan");
    }

    @Test
    void forgotAndResendAlwaysAnswerGenericStatus() {
        assertThat(controller.forgot(new ForgotRequest("adil@example.com")))
            .containsEntry("success", true)
            .containsEntry("status", "reset_sent");
        assertThat(controller.resend(new ResendRequest("adil@example.com")))
            .containsEntry("success", true)
            .containsEntry("status", "verification_sent");
    }

    @Test
    void confirmSuccessSetsHttpOnlyCookies() {
        when(supabase.confirmEmail("token-hash", "signup"))
            .thenReturn(new AuthTokens("access-1", "refresh-1", 3600));
        MockHttpServletResponse response = new MockHttpServletResponse();

        Map<String, Object> body = controller.confirm(
            new ConfirmRequest("token-hash", "signup"), response);

        assertThat(body).containsEntry("success", true)
            .containsEntry("status", "signed_in");
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE))
            .anyMatch(cookie -> cookie.startsWith("hf_access=access-1")
                && cookie.contains("HttpOnly"))
            .anyMatch(cookie -> cookie.startsWith("hf_refresh=refresh-1")
                && cookie.contains("HttpOnly"));
    }

    @Test
    void confirmInvalidTokenIsGenericBadRequest() {
        when(supabase.confirmEmail("bad-hash", "email"))
            .thenThrow(new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_or_expired_link",
                "This link is invalid or has expired. Request a new one."));

        assertThatThrownBy(() -> controller.confirm(
                new ConfirmRequest("bad-hash", "email"),
                new MockHttpServletResponse()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException api = (ApiException) error;
                assertThat(api.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(api.code()).isEqualTo("invalid_or_expired_link");
            });
    }

    @Test
    void resetSuccessSetsHttpOnlyCookies() {
        when(supabase.resetPassword("token-hash", "new-long-password"))
            .thenReturn(new AuthTokens("access-2", "refresh-2", 3600));
        MockHttpServletResponse response = new MockHttpServletResponse();

        Map<String, Object> body = controller.reset(
            new ResetRequest("token-hash", "new-long-password"), response);

        assertThat(body).containsEntry("success", true)
            .containsEntry("status", "signed_in");
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE))
            .anyMatch(cookie -> cookie.startsWith("hf_access=access-2")
                && cookie.contains("HttpOnly"));
        verify(supabase).resetPassword("token-hash", "new-long-password");
    }

    @Test
    void shortPasswordsAndBadConfirmTypeFailValidation() {
        assertThat(validator.validate(new SignupRequest(
            "adil@example.com", "short", null))).isNotEmpty();
        assertThat(validator.validate(new ResetRequest(
            "token-hash", "short"))).isNotEmpty();
        assertThat(validator.validate(new ConfirmRequest(
            "token-hash", "recovery"))).isNotEmpty();
        assertThat(validator.validate(new SignupRequest(
            "adil@example.com", "long-enough-password", null))).isEmpty();
    }

    @Test
    void logoutClearsCookiesEvenWhenProviderFails() {
        org.mockito.Mockito.doThrow(new ApiException(
                HttpStatus.SERVICE_UNAVAILABLE, "auth_unavailable",
                "down"))
            .when(supabase).logout("access-1");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("hf_access", "access-1"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        Map<String, Object> body = controller.logout(request, response);

        assertThat(body).containsEntry("success", true)
            .containsEntry("status", "signed_out");
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE))
            .anyMatch(cookie -> cookie.startsWith("hf_access=")
                && cookie.contains("Max-Age=0"));
    }

    @Test
    void refreshProviderFailureIsNotSessionExpired() {
        when(supabase.refresh("refresh-1"))
            .thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "auth_unavailable", "down"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("hf_refresh", "refresh-1"));

        assertThatThrownBy(() -> controller.refresh(
                request, new MockHttpServletResponse()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).code())
                .isEqualTo("auth_unavailable"));
    }
}
