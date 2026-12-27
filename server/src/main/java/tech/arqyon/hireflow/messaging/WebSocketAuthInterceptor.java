package tech.arqyon.hireflow.messaging;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import tech.arqyon.hireflow.identity.SessionCookies;

/**
 * Authenticates the WebSocket handshake from the hf_access cookie
 * (website) or a Bearer token (mobile), reusing the same Supabase
 * JWT decoder as the REST API. Unauthenticated handshakes are
 * rejected; the user id becomes the STOMP principal name, which is
 * what /user/queue/messages routing keys on.
 */
@Component
public class WebSocketAuthInterceptor implements HandshakeInterceptor {

    static final String USER_ID_ATTRIBUTE = "hireflowUserId";

    private final JwtDecoder jwtDecoder;

    public WebSocketAuthInterceptor(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        String token = bearerToken(request);
        if (token == null) {
            token = cookieToken(request);
        }
        if (token == null) {
            return false;
        }
        try {
            String subject = jwtDecoder.decode(token).getSubject();
            UUID.fromString(subject);
            attributes.put(USER_ID_ATTRIBUTE, subject);
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request,
                               ServerHttpResponse response,
                               WebSocketHandler wsHandler,
                               Exception exception) {
        // Nothing to clean up.
    }

    private String bearerToken(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring("Bearer ".length()).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }

    private String cookieToken(ServerHttpRequest request) {
        String cookieHeader = request.getHeaders().getFirst("Cookie");
        if (cookieHeader == null) {
            return null;
        }
        for (String part : cookieHeader.split(";")) {
            String trimmed = part.trim();
            if (trimmed.startsWith(SessionCookies.ACCESS_COOKIE + "=")) {
                String token = trimmed.substring(
                    SessionCookies.ACCESS_COOKIE.length() + 1).trim();
                return token.isEmpty() ? null : token;
            }
        }
        return null;
    }
}
