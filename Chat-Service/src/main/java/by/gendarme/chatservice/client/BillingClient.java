package by.gendarme.chatservice.client;

import by.gendarme.chatservice.config.ChatProperties;
import by.gendarme.chatservice.exception.InsufficientQuotaException;
import by.gendarme.chatservice.exception.ProviderException;
import by.gendarme.shared.security.Headers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Component
public class BillingClient {

    private final WebClient webClient;
    private final String internalToken;
    private final ObjectMapper objectMapper;

    public BillingClient(WebClient.Builder builder,
                         ChatProperties properties,
                         @Value("${nexus.internal-token}") String internalToken,
                         ObjectMapper objectMapper) {
        this.webClient = builder.baseUrl(properties.getBillingServiceUrl()).build();
        this.internalToken = internalToken;
        this.objectMapper = objectMapper;
    }

    public Mono<ReserveResponse> reserve(UUID requestId, UUID userId, long estimatedTokens,
                                         String model, boolean free) {
        return webClient.post()
                .uri("/internal/billing/reservations")
                .header(Headers.INTERNAL_TOKEN, internalToken)
                .bodyValue(new ReserveRequest(requestId, userId, estimatedTokens, model, free))
                .exchangeToMono(response -> {
                    if (response.statusCode().value() == 402) {
                        return response.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .flatMap(body -> {
                                    long available = extractAvailable(body);
                                    return Mono.error(new InsufficientQuotaException(estimatedTokens, available));
                                });
                    }
                    if (response.statusCode().is2xxSuccessful()) {
                        return response.bodyToMono(ReserveResponse.class);
                    }
                    return response.bodyToMono(String.class)
                            .flatMap(body -> Mono.error(new ProviderException(
                                    "Billing reserve failed: " + body)));
                })
                .onErrorMap(ex -> !(ex instanceof InsufficientQuotaException)
                                && !(ex instanceof ProviderException),
                        ex -> new ProviderException("Billing service is unavailable", ex));
    }

    public Mono<SettleResponse> settle(UUID requestId, SettleRequest request) {
        return webClient.post()
                .uri("/internal/billing/reservations/{requestId}/settle", requestId)
                .header(Headers.INTERNAL_TOKEN, internalToken)
                .bodyValue(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .map(body -> new ProviderException("Billing settle failed: " + body)))
                .bodyToMono(SettleResponse.class)
                .onErrorMap(ex -> !(ex instanceof ProviderException),
                        ex -> new ProviderException("Billing service is unavailable", ex));
    }

    public Mono<Void> release(UUID requestId) {
        return webClient.post()
                .uri("/internal/billing/reservations/{requestId}/release", requestId)
                .header(Headers.INTERNAL_TOKEN, internalToken)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response -> response.bodyToMono(String.class)
                        .map(body -> new ProviderException("Billing release failed: " + body)))
                .bodyToMono(Void.class)
                .onErrorResume(ex -> Mono.empty());
    }

    public Mono<BalanceResponse> balance(UUID userId) {
        return webClient.get()
                .uri("/internal/billing/balance/{userId}", userId)
                .header(Headers.INTERNAL_TOKEN, internalToken)
                .retrieve()
                .bodyToMono(BalanceResponse.class);
    }

    private long extractAvailable(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            return root.path("details").path("available").asLong(0);
        } catch (Exception ex) {
            return 0;
        }
    }
}
