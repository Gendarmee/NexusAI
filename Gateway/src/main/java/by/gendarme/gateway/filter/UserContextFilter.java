package by.gendarme.gateway.filter;

import by.gendarme.gateway.security.NexusPrincipal;
import by.gendarme.gateway.security.RequestIdWebFilter;
import by.gendarme.shared.security.Headers;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class UserContextFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(context -> context.getAuthentication())
                .filter(Authentication::isAuthenticated)
                .map(authentication -> withIdentity(exchange, authentication))
                .defaultIfEmpty(stripIdentityHeaders(exchange))
                .flatMap(chain::filter);
    }

    private ServerWebExchange withIdentity(ServerWebExchange exchange, Authentication authentication) {
        ServerHttpRequest.Builder builder = exchange.getRequest().mutate();
        builder.headers(headers -> {
            headers.remove(Headers.USER_ID);
            headers.remove(Headers.USER_EMAIL);
            headers.remove(Headers.USER_NAME);
            headers.remove(Headers.USER_ROLES);
        });

        Object principal = authentication.getPrincipal();
        if (principal instanceof NexusPrincipal nexusPrincipal) {
            builder.header(Headers.USER_ID, nexusPrincipal.userId().toString());
            if (nexusPrincipal.email() != null) {
                builder.header(Headers.USER_EMAIL, nexusPrincipal.email());
            }
            if (nexusPrincipal.displayName() != null) {
                builder.header(Headers.USER_NAME, nexusPrincipal.displayName());
            }
            builder.header(Headers.USER_ROLES, String.join(",", nexusPrincipal.roles()));
        } else if (principal instanceof Jwt jwt) {
            builder.header(Headers.USER_ID, userId(jwt).toString());
            String email = jwt.getClaimAsString("email");
            if (email != null) {
                builder.header(Headers.USER_EMAIL, email);
            }
            String name = jwt.getClaimAsString("name");
            if (name != null) {
                builder.header(Headers.USER_NAME, name);
            }
            Set<String> roles = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .map(role -> role.startsWith("ROLE_") ? role.substring(5) : role)
                    .collect(Collectors.toSet());
            builder.header(Headers.USER_ROLES, String.join(",", roles));
        }

        String requestId = exchange.getAttribute(RequestIdWebFilter.ATTRIBUTE);
        if (requestId != null) {
            builder.header(Headers.REQUEST_ID, requestId);
        }
        return exchange.mutate().request(builder.build()).build();
    }

    private UUID userId(Jwt jwt) {
        String subject = jwt.getSubject();
        if (subject == null || subject.isBlank()) {
            subject = jwt.getClaimAsString("preferred_username");
        }
        if (subject == null || subject.isBlank()) {
            subject = jwt.getClaimAsString("email");
        }
        if (subject == null || subject.isBlank()) {
            subject = "unknown";
        }
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException ex) {
            return UUID.nameUUIDFromBytes(("keycloak:" + subject).getBytes(StandardCharsets.UTF_8));
        }
    }

    private ServerWebExchange stripIdentityHeaders(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(Headers.USER_ID);
                    headers.remove(Headers.USER_EMAIL);
                    headers.remove(Headers.USER_NAME);
                    headers.remove(Headers.USER_ROLES);
                })
                .build();
        return exchange.mutate().request(request).build();
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 10;
    }
}
