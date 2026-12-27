package tech.arqyon.hireflow.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tech.arqyon.hireflow.identity.ProfileRepository;

/**
 * The one enforcement place for moderation account status.
 * Suspended accounts cannot write at all (logout still works).
 * Restricted accounts cannot create posts, send messages, or send
 * connection requests. Reads stay open for both.
 */
public class AccountStatusFilter extends OncePerRequestFilter {

    private static final Set<String> SAFE_METHODS =
        Set.of("GET", "HEAD", "OPTIONS");

    private final ProfileRepository profiles;

    public AccountStatusFilter(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        if (SAFE_METHODS.contains(request.getMethod())
                || "/api/v1/auth/logout"
                    .equals(request.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }
        UUID userId = callerId();
        if (userId == null) {
            chain.doFilter(request, response);
            return;
        }
        String status = profiles.findById(userId)
            .map(profile -> profile.getAccountStatus())
            .orElse("active");
        if ("suspended".equals(status)) {
            reject(response, "account_suspended",
                "This account is suspended.");
            return;
        }
        if ("restricted".equals(status)
                && isRestrictedAction(request)) {
            reject(response, "account_restricted",
                "This account is restricted from this action.");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isRestrictedAction(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return false;
        }
        String path = request.getRequestURI();
        return "/api/v1/posts".equals(path)
            || "/api/v1/connections".equals(path)
            || "/api/v1/conversations/direct".equals(path)
            || "/api/v1/conversations/group".equals(path)
            || path.matches(
                "/api/v1/conversations/[^/]+/messages");
    }

    private UUID callerId() {
        Authentication auth = SecurityContextHolder.getContext()
            .getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            try {
                return UUID.fromString(
                    jwtAuth.getToken().getSubject());
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        return null;
    }

    private void reject(HttpServletResponse response, String code,
                        String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.getWriter().write(
            "{\"code\":\"" + code + "\",\"message\":\"" + message
                + "\",\"fields\":{},\"requestId\":\""
                + UUID.randomUUID() + "\",\"timestamp\":\""
                + Instant.now() + "\"}");
    }
}
