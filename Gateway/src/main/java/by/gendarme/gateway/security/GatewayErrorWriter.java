package by.gendarme.gateway.security;

import by.gendarme.shared.api.ApiError;
import by.gendarme.shared.security.Headers;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class GatewayErrorWriter {

    private final ObjectMapper objectMapper;

    public GatewayErrorWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        return write(exchange, HttpStatus.UNAUTHORIZED, "authentication_required", message);
    }

    public Mono<Void> forbidden(ServerWebExchange exchange, String message) {
        return write(exchange, HttpStatus.FORBIDDEN, "forbidden", message);
    }

    public Mono<Void> unavailable(ServerWebExchange exchange, String message) {
        return write(exchange, HttpStatus.SERVICE_UNAVAILABLE, "service_unavailable", message);
    }

    public Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String code, String message) {
        var response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.empty();
        }
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String requestId = exchange.getAttribute(RequestIdWebFilter.ATTRIBUTE);

        Object body;
        if (exchange.getRequest().getPath().value().startsWith("/v1/")) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("message", message);
            error.put("type", status == HttpStatus.UNAUTHORIZED ? "invalid_request_error" : "server_error");
            error.put("param", null);
            error.put("code", code);
            body = Map.of("error", error);
        } else {
            body = ApiError.of(code, message, requestId);
        }

        byte[] bytes = objectMapper.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }
}
