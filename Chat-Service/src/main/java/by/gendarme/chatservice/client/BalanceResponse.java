package by.gendarme.chatservice.client;

import java.util.UUID;

public record BalanceResponse(
        UUID userId,
        long balance,
        long reserved,
        long available,
        long lifetimeGranted,
        long lifetimeSpent
) {
}
