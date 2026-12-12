package by.gendarme.chatservice.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ServerWebInputException;

import java.util.Map;

@Slf4j
@RestControllerAdvice
public class OpenAiExceptionHandler {

    @ExceptionHandler(ModelNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleModel(ModelNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "invalid_request_error", "model_not_found");
    }

    @ExceptionHandler(CapabilityNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleCapability(CapabilityNotSupportedException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "invalid_request_error", "capability_mismatch");
    }

    @ExceptionHandler(InsufficientQuotaException.class)
    public ResponseEntity<Map<String, Object>> handleQuota(InsufficientQuotaException ex) {
        return error(HttpStatus.PAYMENT_REQUIRED, ex.getMessage(), "insufficient_quota", "insufficient_quota");
    }

    @ExceptionHandler(RateLimitException.class)
    public ResponseEntity<Map<String, Object>> handleRateLimit(RateLimitException ex) {
        return error(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), "rate_limit_error", "rate_limit_exceeded");
    }

    @ExceptionHandler(ProviderUnavailableException.class)
    public ResponseEntity<Map<String, Object>> handleUnavailable(ProviderUnavailableException ex) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), "server_error", "provider_unavailable");
    }

    @ExceptionHandler(ProviderException.class)
    public ResponseEntity<Map<String, Object>> handleProvider(ProviderException ex) {
        log.warn("AI provider error: {}", ex.getMessage());
        return error(HttpStatus.BAD_GATEWAY, ex.getMessage(), "server_error", "provider_error");
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(NotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), "invalid_request_error", "not_found");
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Map<String, Object>> handleForbidden(ForbiddenException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage(), "invalid_request_error", "forbidden");
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<Map<String, Object>> handleInvalid(InvalidRequestException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage(), "invalid_request_error", "invalid_request");
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(WebExchangeBindException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
        String message = fieldError == null
                ? "Request validation failed"
                : fieldError.getField() + ": " + fieldError.getDefaultMessage();
        return error(HttpStatus.BAD_REQUEST, message, "invalid_request_error", "validation_error");
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<Map<String, Object>> handleInput(ServerWebInputException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getReason() == null ? "Invalid request body" : ex.getReason(),
                "invalid_request_error", "invalid_request");
    }

    @ExceptionHandler(DataBufferLimitException.class)
    public ResponseEntity<Map<String, Object>> handleTooLarge(DataBufferLimitException ex) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "Uploaded payload is too large",
                "invalid_request_error", "payload_too_large");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        log.error("Unhandled chat-service error", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error",
                "server_error", "internal_error");
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message,
                                                      String type, String code) {
        return ResponseEntity.status(status).body(OpenAiErrors.body(message, type, code));
    }
}
