package tech.arqyon.hireflow.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tech.arqyon.hireflow.identity.Profile;
import tech.arqyon.hireflow.identity.ProfileRepository;

class HardeningTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenBucketLimitsThenRefills() {
        RateLimiter limiter = new RateLimiter();
        long start = 1_000_000L;
        for (int i = 0; i < 10; i++) {
            assertThat(limiter.tryAcquire("auth:ip:1", 10, start)
                .allowed()).isTrue();
        }
        RateLimiter.Result blocked =
            limiter.tryAcquire("auth:ip:1", 10, start);
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isGreaterThan(0);
        // One minute later the bucket is full again.
        assertThat(limiter.tryAcquire("auth:ip:1", 10, start + 60_000)
            .allowed()).isTrue();
        // A different key has its own bucket.
        assertThat(limiter.tryAcquire("auth:ip:2", 10, start)
            .allowed()).isTrue();
    }

    @Test
    void suspendedAccountCannotWriteButCanLogout() throws Exception {
        UUID userId = UUID.randomUUID();
        ProfileRepository profiles = mock(ProfileRepository.class);
        Profile profile = new Profile(userId, "user-one", "User");
        profile.setAccountStatus("suspended");
        when(profiles.findById(userId)).thenReturn(Optional.of(profile));
        signIn(userId);
        AccountStatusFilter filter = new AccountStatusFilter(profiles);

        MockHttpServletRequest write =
            new MockHttpServletRequest("POST", "/api/v1/posts");
        MockHttpServletResponse writeResponse =
            new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        filter.doFilter(write, writeResponse, chain);
        assertThat(writeResponse.getStatus()).isEqualTo(403);
        assertThat(writeResponse.getContentAsString())
            .contains("account_suspended");
        verify(chain, never()).doFilter(write, writeResponse);

        MockHttpServletRequest logout = new MockHttpServletRequest(
            "POST", "/api/v1/auth/logout");
        MockHttpServletResponse logoutResponse =
            new MockHttpServletResponse();
        filter.doFilter(logout, logoutResponse, chain);
        verify(chain).doFilter(logout, logoutResponse);
    }

    @Test
    void restrictedAccountCannotPostOrMessageButCanApply()
            throws Exception {
        UUID userId = UUID.randomUUID();
        ProfileRepository profiles = mock(ProfileRepository.class);
        Profile profile = new Profile(userId, "user-one", "User");
        profile.setAccountStatus("restricted");
        when(profiles.findById(userId)).thenReturn(Optional.of(profile));
        signIn(userId);
        AccountStatusFilter filter = new AccountStatusFilter(profiles);
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest post =
            new MockHttpServletRequest("POST", "/api/v1/posts");
        MockHttpServletResponse postResponse =
            new MockHttpServletResponse();
        filter.doFilter(post, postResponse, chain);
        assertThat(postResponse.getStatus()).isEqualTo(403);
        assertThat(postResponse.getContentAsString())
            .contains("account_restricted");

        MockHttpServletRequest apply = new MockHttpServletRequest(
            "POST", "/api/v1/jobs/" + UUID.randomUUID()
                + "/applications");
        MockHttpServletResponse applyResponse =
            new MockHttpServletResponse();
        filter.doFilter(apply, applyResponse, chain);
        verify(chain).doFilter(apply, applyResponse);
    }

    private void signIn(UUID userId) {
        Jwt jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .subject(userId.toString())
            .build();
        SecurityContextHolder.getContext()
            .setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
