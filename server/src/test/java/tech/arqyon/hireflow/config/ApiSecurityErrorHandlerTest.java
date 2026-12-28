package tech.arqyon.hireflow.config;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;

class ApiSecurityErrorHandlerTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ApiSecurityErrorHandler handler =
        new ApiSecurityErrorHandler(mapper);

    @Test
    void unauthenticatedResponseUsesStandardApiErrorShape() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("requestId", "request-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.commence(request, response,
            new InsufficientAuthenticationException("private detail"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).isEqualTo("application/json");
        JsonNode body = mapper.readTree(response.getContentAsString());
        assertThat(body.has("code")).isTrue();
        assertThat(body.has("message")).isTrue();
        assertThat(body.has("fields")).isTrue();
        assertThat(body.has("requestId")).isTrue();
        assertThat(body.has("timestamp")).isTrue();
        assertThat(body.get("code").asText()).isEqualTo("unauthorized");
        assertThat(body.get("requestId").asText()).isEqualTo("request-123");
        assertThat(response.getContentAsString()).doesNotContain("private detail");
    }

    @Test
    void forbiddenResponseUsesStandardApiErrorShape() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response,
            new AccessDeniedException("private detail"));

        assertThat(response.getStatus()).isEqualTo(403);
        JsonNode body = mapper.readTree(response.getContentAsString());
        assertThat(body.get("code").asText()).isEqualTo("forbidden");
        assertThat(body.has("requestId")).isTrue();
        assertThat(response.getContentAsString()).doesNotContain("private detail");
    }
}
