package tech.arqyon.hireflow.messaging;

import java.security.Principal;
import java.util.Arrays;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

/**
 * STOMP over WebSocket at /ws. The handshake itself is permitted by
 * SecurityConfig but authenticated in WebSocketAuthInterceptor;
 * a CONNECT without that principal is rejected here too. New
 * messages are pushed to /user/queue/messages. Presence and typing
 * indicators are later work, not built yet.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor authInterceptor;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            WebSocketAuthInterceptor authInterceptor,
            @Value("${hireflow.cors.allowed-origins}")
            String allowedOrigins) {
        this.authInterceptor = authInterceptor;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .toArray(String[]::new);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
            .setAllowedOriginPatterns(allowedOrigins)
            .addInterceptors(authInterceptor)
            .setHandshakeHandler(new DefaultHandshakeHandler() {
                @Override
                protected Principal determineUser(
                        org.springframework.http.server.ServerHttpRequest request,
                        org.springframework.web.socket.WebSocketHandler wsHandler,
                        Map<String, Object> attributes) {
                    Object userId = attributes.get(
                        WebSocketAuthInterceptor.USER_ID_ATTRIBUTE);
                    return userId == null ? null
                        : () -> userId.toString();
                }
            });
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue", "/topic");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(
            ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message,
                                      MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor
                    .getAccessor(message, StompHeaderAccessor.class);
                if (accessor != null
                        && StompCommand.CONNECT.equals(
                            accessor.getCommand())
                        && accessor.getUser() == null) {
                    throw new MessageDeliveryException(
                        "Unauthenticated WebSocket connect.");
                }
                return message;
            }
        });
    }
}
