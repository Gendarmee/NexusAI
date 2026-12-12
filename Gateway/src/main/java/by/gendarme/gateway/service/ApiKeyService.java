package by.gendarme.gateway.service;

import by.gendarme.gateway.config.GatewayProperties;
import by.gendarme.gateway.security.ApiKeyValidationResponse;
import by.gendarme.gateway.security.NexusPrincipal;
import by.gendarme.shared.security.Headers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class ApiKeyService {

    private final WebClient webClient;
    private final ReactiveStringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final GatewayProperties properties;
    private final String internalToken;

    public ApiKeyService(WebClient.Builder builder,
                         GatewayProperties properties,
                         ReactiveStringRedisTemplate redis,
                         ObjectMapper objectMapper,
                         @Value("${nexus.internal-token}") String internalToken) {
        this.webClient = builder.baseUrl(properties.getUserServiceUrl()).build();
        this.properties = properties;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.internalToken = internalToken;
    }

    public Mono<Optional<NexusPrincipal>> validate(String apiKey) {
        String cacheKey = "nexus:apikey:" + sha256(apiKey);
        return redis.opsForValue().get(cacheKey)
                .flatMap(json -> {
                    Optional<NexusPrincipal> cached = parseCached(json);
                    return cached.isPresent() ? Mono.just(cached) : fetchAndCache(apiKey, cacheKey);
                })
                .switchIfEmpty(fetchAndCache(apiKey, cacheKey))
                .onErrorResume(ex -> fetchAndCache(apiKey, cacheKey));
    }

    private Mono<Optional<NexusPrincipal>> fetchAndCache(String apiKey, String cacheKey) {
        return webClient.post()
                .uri("/internal/api-keys/validate")
                .header(Headers.INTERNAL_TOKEN, internalToken)
                .bodyValue(Map.of("key", apiKey))
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .map(body -> new IllegalStateException("API key validation failed: " + body)))
                .bodyToMono(ApiKeyValidationResponse.class)
                .flatMap(response -> {
                    if (!response.valid() || response.userId() == null) {
                        return Mono.just(Optional.<NexusPrincipal>empty());
                    }
                    NexusPrincipal principal = new NexusPrincipal(
                            response.userId(),
                            response.email(),
                            response.displayName(),
                            response.roles() == null ? Set.of("USER") : response.roles()
                    );
                    String json = objectMapper.writeValueAsString(principal);
                    return redis.opsForValue()
                            .set(cacheKey, json, Duration.ofSeconds(properties.getApiKeyCacheTtlSeconds()))
                            .onErrorResume(ex -> Mono.empty())
                            .thenReturn(Optional.of(principal));
                })
                .onErrorResume(ex -> Mono.error(new IllegalStateException(
                        "User service is unavailable for API key validation", ex)));
    }

    private Optional<NexusPrincipal> parseCached(String json) {
        try {
            return Optional.of(objectMapper.readValue(json, NexusPrincipal.class));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot hash API key", ex);
        }
    }
}
