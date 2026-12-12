package by.gendarme.userservice.security;

import by.gendarme.shared.api.ApiError;
import by.gendarme.shared.security.Headers;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

/**
 * The gateway is the only public ingress. Downstream services trust the
 * identity headers it injects, but still reject direct calls without them.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class GatewayAuthFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;
    private final String internalToken;

    public GatewayAuthFilter(ObjectMapper objectMapper,
                             @Value("${nexus.internal-token}") String internalToken) {
        this.objectMapper = objectMapper;
        this.internalToken = internalToken;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/swagger-ui")
                || path.equals("/swagger-ui.html")
                || path.equals("/error");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();

        if (path.startsWith("/internal/")) {
            String provided = request.getHeader(Headers.INTERNAL_TOKEN);
            if (provided == null || !constantTimeEquals(provided, internalToken)) {
                writeError(response, 401, "invalid_internal_token",
                        "Internal token is missing or invalid", request);
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        String userId = request.getHeader(Headers.USER_ID);
        if (userId == null || userId.isBlank()) {
            writeError(response, 401, "authentication_required",
                    "Authentication is required", request);
            return;
        }

        try {
            UUID id = UUID.fromString(userId);
            Set<String> roles = UserContext.parseRoles(request.getHeader(Headers.USER_ROLES));
            UserContext context = new UserContext(
                    id,
                    request.getHeader(Headers.USER_EMAIL),
                    request.getHeader(Headers.USER_NAME),
                    roles
            );
            request.setAttribute(CurrentUserArgumentResolver.ATTRIBUTE, context);
            filterChain.doFilter(request, response);
        } catch (IllegalArgumentException ex) {
            writeError(response, 401, "invalid_user_id",
                    "Gateway supplied an invalid user id", request);
        }
    }

    private void writeError(HttpServletResponse response,
                            int status,
                            String code,
                            String message,
                            HttpServletRequest request) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                ApiError.of(code, message, request.getHeader(Headers.REQUEST_ID))));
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
