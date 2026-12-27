package tech.arqyon.hireflow.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-user (or per-IP when anonymous) rate limits:
 * auth endpoints 10/min, search 60/min, other writes 120/min.
 * Answers 429 with code rate_limited and a Retry-After header.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> SAFE_METHODS =
        Set.of("GET", "HEAD", "OPTIONS");

    private final RateLimiter limiter;
    private final boolean enabled;

    public RateLimitFilter(
            RateLimiter limiter,
            @Value("${hireflow.rate-limit.enabled:true}")
            boolean enabled) {
        this.limiter = limiter;
        this.enabled = enabled;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        if (!enabled) {
            chain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        String bucketName;
        int limit;
        if (path.startsWith("/api/v1/auth/")) {
            bucketName = "auth";
            limit = 10;
        } else if (path.startsWith("/api/v1/search")) {
            bucketName = "search";
            limit = 60;
        } else if (!SAFE_METHODS.contains(request.getMethod())
                && path.startsWith("/api/")) {
            bucketName = "write";
            limit = 120;
        } else {
            chain.doFilter(request, response);
            return;
        }
        String key = bucketName + ":" + callerKey(request);
        RateLimiter.Result result = limiter.tryAcquire(key, limit);
        if (!result.allowed()) {
            response.setStatus(429);
            response.setHeader("Retry-After",
                Long.toString(result.retryAfterSeconds()));
            response.setContentType("application/json");
            response.getWriter().write(
                "{\"code\":\"rate_limited\","
                    + "\"message\":\"Too many requests. "
                    + "Please retry shortly.\",\"fields\":{},"
                    + "\"requestId\":\"" + UUID.randomUUID() + "\","
                    + "\"timestamp\":\"" + Instant.now() + "\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private String callerKey(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext()
            .getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return "user:" + jwtAuth.getToken().getSubject();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return "ip:" + forwarded.split(",")[0].trim();
        }
        return "ip:" + request.getRemoteAddr();
    }
}
