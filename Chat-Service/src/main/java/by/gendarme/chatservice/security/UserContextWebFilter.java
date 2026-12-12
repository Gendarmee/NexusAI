package by.gendarme.chatservice.security;

import by.gendarme.chatservice.exception.OpenAiErrors;
import by.gendarme.shared.api.ApiError;
import by.gendarme.shared.security.Headers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class UserContextWebFilter implements WebFilter {

    private final ObjectMapper objectMapper;
    private final String internalToken;

    public UserContextWebFilter(ObjectMapper objectMapper,
                                @Value("${nexus.internal-token}") String internalToken) {
        this.objectMapper = objectMapper;
        this.internalToken = internalToken;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        HttpMethod method = exchange.getRequest().getMethod();

        if (method == HttpMethod.OPTIONS || isPublic(path)) {
            return chain.filter(exchange);
        }

        if (path.startsWith("/internal/")) {
            String provided = exchange.getRequest().getHeaders().getFirst(Headers.INTERNAL_TOKEN);
            if (provided == null || !constantTimeEquals(provided, internalToken)) {
                return writeError(exchange, 401, "invalid_internal_token",
                        "Internal token is missing or invalid");
            }
            exchange.getAttributes().put("nexus.internal", true);
            return chain.filter(exchange);
        }

        String userId = exchange.getRequest().getHeaders().getFirst(Headers.USER_ID);
        if (userId == null || userId.isBlank()) {
            return writeError(exchange, 401, "authentication_required",
                    "Authentication is required");
        }

        try {
            UUID id = UUID.fromString(userId);
            Set<String> roles = UserContext.parseRoles(
                    exchange.getRequest().getHeaders().getFirst(Headers.USER_ROLES));
            exchange.getAttributes().put(CurrentUserArgumentResolver.ATTRIBUTE,
                    new UserContext(id,
                            exchange.getRequest().getHeaders().getFirst(Headers.USER_EMAIL),
                            exchange.getRequest().getHeaders().getFirst(Headers.USER_NAME),
                            roles));
            return chain.filter(exchange);
        } catch (IllegalArgumentException ex) {
            return writeError(exchange, 401, "invalid_user_id",
                    "Gateway supplied an invalid user id");
        }
    }

    private boolean isPublic(String path) {
        return path.startsWith("/actuator")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/webjars")
                || path.equals("/v1/models")
                || path.equals("/api/v1/models")
                || path.equals("/error");
    }

    private Mono<Void> writeError(ServerWebExchange exchange, int status, String code, String message) {
        var response = exchange.getResponse();
        response.setStatusCode(org.springframework.http.HttpStatus.valueOf(status));
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String requestId = exchange.getAttribute(RequestIdWebFilter.ATTRIBUTE);
        Object body = exchange.getRequest().getPath().value().startsWith("/v1/")
                ? OpenAiErrors.body(message, "invalid_request_error", code)
                : ApiError.of(code, message, requestId);
        byte[] bytes = objectMapper.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    private boolean constantTimeEquals(String left, String right) {
        if (left == null || right == null || left.length() != right.length()) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < left.length(); i++) {
            result |= left.charAt(i) ^ right.charAt(i);
        }
        return result == 0;
    }
}
