package by.gendarme.gateway.config;

import by.gendarme.gateway.security.JwtRoleConverter;
import by.gendarme.gateway.service.ApiKeyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.context.WebSessionServerSecurityContextRepository;
import reactor.core.publisher.Mono;

@Slf4j
@Configuration
public class ResourceServerConfig {

    @Bean
    public ReactiveAuthenticationManager resourceServerAuthenticationManager(
            ReactiveJwtDecoder jwtDecoder,
            ApiKeyService apiKeyService) {
        return authentication -> {
            if (!(authentication instanceof BearerTokenAuthenticationToken bearer)) {
                return Mono.empty();
            }
            String token = bearer.getToken();
            if (token.startsWith("nx_")) {
                return apiKeyService.validate(token)
                        .flatMap(optional -> optional
                                .map(principal -> (Authentication) new UsernamePasswordAuthenticationToken(
                                        principal,
                                        token,
                                        JwtRoleConverter.authorities(principal.roles())))
                                .map(Mono::just)
                                .orElseGet(Mono::empty))
                        .doOnError(ex -> log.warn("API key authentication failed: {}", ex.getMessage()))
                        .onErrorResume(ex -> Mono.empty());
            }
            return jwtDecoder.decode(token)
                    .map(jwt -> (Authentication) new JwtAuthenticationToken(
                            jwt,
                            JwtRoleConverter.authorities(JwtRoleConverter.roles(jwt)),
                            principalName(jwt)))
                    .doOnError(ex -> log.warn("JWT decode failed: {}", ex.getMessage()));
        };
    }

    @Bean
    public AuthenticationWebFilter gatewayAuthenticationWebFilter(
            ReactiveAuthenticationManager resourceServerAuthenticationManager) {
        AuthenticationWebFilter filter = new AuthenticationWebFilter(resourceServerAuthenticationManager);
        filter.setServerAuthenticationConverter(new ServerBearerTokenAuthenticationConverter());
        filter.setSecurityContextRepository(new WebSessionServerSecurityContextRepository());
        return filter;
    }

    private String principalName(org.springframework.security.oauth2.jwt.Jwt jwt) {
        String name = jwt.getSubject();
        if (name == null || name.isBlank()) {
            name = jwt.getClaimAsString("preferred_username");
        }
        if (name == null || name.isBlank()) {
            name = jwt.getClaimAsString("email");
        }
        return name == null ? "unknown" : name;
    }
}
