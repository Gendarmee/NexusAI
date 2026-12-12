package by.gendarme.billingservice.dto;

public record SettleResponse(
        long chargedTokens,
        long balance,
        long available
) {
}
