package by.gendarme.chatservice.client;

public record SettleResponse(
        long chargedTokens,
        long balance,
        long available
) {
}
