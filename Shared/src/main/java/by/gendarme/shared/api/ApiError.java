package by.gendarme.shared.api;

import java.time.Instant;
import java.util.Map;

/**
 * Uniform error body returned by every NexusAI service and by the gateway.
 */
public record ApiError(
        String code,
        String message,
        String requestId,
        Instant timestamp,
        Map<String, Object> details
) {
    public static ApiError of(String code, String message, String requestId) {
        return new ApiError(code, message, requestId, Instant.now(), Map.of());
    }

    public static ApiError of(String code, String message, String requestId, Map<String, Object> details) {
        return new ApiError(code, message, requestId, Instant.now(), details == null ? Map.of() : details);
    }
}
