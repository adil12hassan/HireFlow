package tech.arqyon.hireflow.identity;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

class SessionCookiesTest {

    private List<String> writeCookies(SessionCookies cookies) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        cookies.write(response,
            new SupabaseAuthClient.AuthTokens("access", "refresh", 3600));
        return response.getHeaders(HttpHeaders.SET_COOKIE);
    }

    @Test
    void laxByDefaultForLocalDevelopment() {
        List<String> headers = writeCookies(new SessionCookies(false, "Lax"));
        assertTrue(headers.stream().allMatch(h -> h.contains("SameSite=Lax")));
        assertTrue(headers.stream().noneMatch(h -> h.contains("Secure")));
    }

    @Test
    void noneForCrossDomainProductionForcesSecure() {
        List<String> headers = writeCookies(new SessionCookies(false, "None"));
        assertTrue(headers.stream().allMatch(h -> h.contains("SameSite=None")));
        assertTrue(headers.stream().allMatch(h -> h.contains("Secure")));
    }

    @Test
    void unknownValueFallsBackToLax() {
        List<String> headers = writeCookies(new SessionCookies(true, "bogus"));
        assertTrue(headers.stream().allMatch(h -> h.contains("SameSite=Lax")));
    }
}
