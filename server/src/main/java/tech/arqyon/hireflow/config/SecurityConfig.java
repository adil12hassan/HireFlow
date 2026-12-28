package tech.arqyon.hireflow.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import tech.arqyon.hireflow.identity.ProfileRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Stateless API security. Supabase Auth issues JWTs; this server only
 * verifies them. No server sessions, no passwords handled here.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CookieSessionFilter cookieSessionFilter;
    private final RateLimitFilter rateLimitFilter;
    private final AccountStatusFilter accountStatusFilter;
    private final ApiSecurityErrorHandler apiSecurityErrorHandler;

    public SecurityConfig(
            CookieSessionFilter cookieSessionFilter,
            RateLimiter rateLimiter,
            ProfileRepository profiles,
            ApiSecurityErrorHandler apiSecurityErrorHandler,
            @Value("${hireflow.rate-limit.enabled:true}")
            boolean rateLimitEnabled) {
        this.cookieSessionFilter = cookieSessionFilter;
        // Built here, not as servlet filter beans, so each runs
        // exactly once inside the security chain.
        this.rateLimitFilter =
            new RateLimitFilter(rateLimiter, rateLimitEnabled);
        this.accountStatusFilter =
            new AccountStatusFilter(profiles);
        this.apiSecurityErrorHandler = apiSecurityErrorHandler;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint(apiSecurityErrorHandler)
                .accessDeniedHandler(apiSecurityErrorHandler))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET,
                    "/actuator/health", "/actuator/health/**", "/actuator/info")
                    .permitAll()
                .requestMatchers(HttpMethod.GET,
                    "/api/v1/public/**", "/api/v1/openapi.yaml")
                    .permitAll()
                // WebSocket handshake only; authentication is enforced
                // in WebSocketAuthInterceptor from cookie or Bearer.
                .requestMatchers("/ws/**")
                    .permitAll()
                .requestMatchers(HttpMethod.POST,
                    "/api/v1/auth/signup",
                    "/api/v1/auth/confirm",
                    "/api/v1/auth/forgot",
                    "/api/v1/auth/reset",
                    "/api/v1/auth/resend",
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout")
                    .permitAll()
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .authenticationEntryPoint(apiSecurityErrorHandler)
                .jwt(Customizer.withDefaults()))
            .addFilterBefore(cookieSessionFilter,
                BearerTokenAuthenticationFilter.class)
            .addFilterAfter(rateLimitFilter,
                BearerTokenAuthenticationFilter.class)
            .addFilterAfter(accountStatusFilter,
                BearerTokenAuthenticationFilter.class)
            .headers(headers -> headers
                .contentTypeOptions(Customizer.withDefaults())
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(referrer -> referrer
                    .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31536000)));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${hireflow.cors.allowed-origins}") String allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .toList());
        config.setAllowedMethods(
            List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(
            List.of("Authorization", "Content-Type", "Idempotency-Key"));
        config.setExposedHeaders(List.of("Retry-After"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
