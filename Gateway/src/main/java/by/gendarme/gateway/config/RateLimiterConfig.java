package by.gendarme.gateway.config;

import by.gendarme.gateway.security.NexusPrincipal;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Objects;

@Configuration
public class RateLimiterConfig {

    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> ReactiveSecurityContextHolder.getContext()
                .map(context -> context.getAuthentication())
                .filter(Objects::nonNull)
                .map(authentication -> {
                    Object principal = authentication.getPrincipal();
                    if (principal instanceof NexusPrincipal nexusPrincipal) {
                        return nexusPrincipal.getName();
                    }
                    if (principal instanceof Jwt jwt) {
                        return jwt.getSubject();
                    }
                    return authentication.getName();
                })
                .filter(Objects::nonNull)
                .switchIfEmpty(Mono.fromSupplier(() -> remoteAddress(exchange)))
                .onErrorResume(ex -> Mono.just("anonymous"));
    }

    private String remoteAddress(ServerWebExchange exchange) {
        var address = exchange.getRequest().getRemoteAddress();
        if (address == null || address.getAddress() == null) {
            return "anonymous";
        }
        return address.getAddress().getHostAddress();
    }
}
