package by.gendarme.chatservice.client;

public record SettleRequest(
        long promptTokens,
        long completionTokens,
        long chargedTokens,
        String model,
        Long latencyMs,
        String status
) {
}
