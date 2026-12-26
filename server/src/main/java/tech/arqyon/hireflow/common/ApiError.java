package tech.arqyon.hireflow.common;

import java.time.Instant;
import java.util.Map;

/** Consistent error body for every API failure. Never leaks internals. */
public record ApiError(
        String code,
        String message,
        Map<String, String> fields,
        String requestId,
        Instant timestamp) {

    public static ApiError of(String code, String message, String requestId) {
        return new ApiError(code, message, Map.of(), requestId, Instant.now());
    }

    public static ApiError validation(Map<String, String> fields, String requestId) {
        return new ApiError(
            "validation_failed",
            "Check the highlighted fields.",
            fields,
            requestId,
            Instant.now());
    }
}
