package tech.arqyon.hireflow.identity;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Website session cookies. Tokens live only in HttpOnly cookies, never
 * in JSON, localStorage, or sessionStorage, so page scripts cannot read
 * them. The refresh cookie is scoped to the auth path only.
 */
@Component
public class SessionCookies {

    public static final String ACCESS_COOKIE = "hf_access";
    public static final String REFRESH_COOKIE = "hf_refresh";

    private final boolean secure;
    private final String sameSite;

    public SessionCookies(
            @Value("${hireflow.cookies.secure:true}") boolean secure,
            @Value("${hireflow.cookies.same-site:Lax}") String sameSite) {
        this.sameSite = normalize(sameSite);
        // Browsers reject SameSite=None without Secure.
        this.secure = secure || "None".equals(this.sameSite);
    }

    private static String normalize(String value) {
        if (value == null) {
            return "Lax";
        }
        return switch (value.trim().toLowerCase()) {
            case "strict" -> "Strict";
            case "none" -> "None";
            default -> "Lax";
        };
    }

    public void write(HttpServletResponse response,
                      SupabaseAuthClient.AuthTokens tokens) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(
            ACCESS_COOKIE, tokens.accessToken(), "/",
            Duration.ofSeconds(Math.max(60, tokens.expiresInSeconds()))));
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(
            REFRESH_COOKIE, tokens.refreshToken(), "/api/v1/auth",
            Duration.ofDays(30)));
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE,
            cookie(ACCESS_COOKIE, "", "/", Duration.ZERO));
        response.addHeader(HttpHeaders.SET_COOKIE,
            cookie(REFRESH_COOKIE, "", "/api/v1/auth", Duration.ZERO));
    }

    public String read(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())
                    && cookie.getValue() != null
                    && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String cookie(String name, String value, String path,
                          Duration maxAge) {
        return ResponseCookie.from(name, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite(sameSite)
            .path(path)
            .maxAge(maxAge)
            .build()
            .toString();
    }
}
