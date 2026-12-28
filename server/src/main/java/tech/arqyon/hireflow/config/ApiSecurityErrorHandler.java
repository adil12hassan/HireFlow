package tech.arqyon.hireflow.config;

import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tech.arqyon.hireflow.common.ApiError;

/** Writes safe, consistent JSON for security failures. */
@Component
public class ApiSecurityErrorHandler
        implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public ApiSecurityErrorHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException exception)
            throws IOException {
        write(request, response, HttpStatus.UNAUTHORIZED,
            "unauthorized", "Authentication is required.");
    }

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException exception)
            throws IOException {
        write(request, response, HttpStatus.FORBIDDEN,
            "forbidden", "You do not have access to this.");
    }

    private void write(HttpServletRequest request,
                       HttpServletResponse response,
                       HttpStatus status, String code, String message)
            throws IOException {
        Object existingId = request.getAttribute("requestId");
        String requestId = existingId == null
            ? UUID.randomUUID().toString() : existingId.toString();
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
            ApiError.of(code, message, requestId));
    }
}
