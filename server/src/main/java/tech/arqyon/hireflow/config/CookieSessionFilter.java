package tech.arqyon.hireflow.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tech.arqyon.hireflow.identity.SessionCookies;

/**
 * Accepts the website session cookie as authentication when no Bearer
 * token is present. Cookie-authenticated writes must come from an
 * allowed origin, which together with SameSite=Lax blocks CSRF.
 *
 * Deliberately NOT a Spring bean: Boot registers every Filter bean
 * with the servlet container as well as the security chain, so this
 * filter could run outside the chain (where the security context it
 * sets is then overwritten) and OncePerRequestFilter would skip the
 * in-chain run, leaving cookie requests anonymous. SecurityConfig
 * constructs it manually, like the other filters, so it runs
 * exactly once inside the security chain.
 */
public class CookieSessionFilter extends OncePerRequestFilter {

    private static final Logger log =
        LoggerFactory.getLogger(CookieSessionFilter.class);

    private static final Set<String> SAFE_METHODS =
        Set.of("GET", "HEAD", "OPTIONS");

    private final JwtDecoder jwtDecoder;
    private final SessionCookies cookies;
    private final Set<String> allowedOrigins;

    public CookieSessionFilter(
            JwtDecoder jwtDecoder,
            SessionCookies cookies,
            @Value("${hireflow.cors.allowed-origins}") String allowedOrigins) {
        this.jwtDecoder = jwtDecoder;
        this.cookies = cookies;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .collect(Collectors.toSet());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        String accessToken = cookies.read(request, SessionCookies.ACCESS_COOKIE);
        if ((authorization == null || authorization.isBlank())
                && accessToken != null
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            if (!SAFE_METHODS.contains(request.getMethod())
                    && !isAllowedOrigin(request.getHeader("Origin"))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            try {
                Jwt jwt = jwtDecoder.decode(accessToken);
                // The authorities argument matters: the one-argument
                // constructor builds an UNauthenticated token, which
                // turns every cookie request into a 403.
                SecurityContextHolder.getContext()
                    .setAuthentication(
                        new JwtAuthenticationToken(jwt, List.of()));
            } catch (JwtException ex) {
                // Expired or invalid cookie: stay anonymous, the
                // authorization rules answer 401 and the web client
                // calls /api/v1/auth/refresh. Log the reason (never
                // the token) so an issuer/JWKS misconfiguration is
                // visible instead of looking like a lost cookie.
                log.warn("Session cookie rejected: {}", ex.getMessage());
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isAllowedOrigin(String origin) {
        return origin != null && allowedOrigins.contains(origin);
    }
}
