package by.gendarme.billingservice.dto;

import by.gendarme.billingservice.entity.TokenAccountEntity;

import java.util.UUID;

public record BalanceResponse(
        UUID userId,
        long balance,
        long reserved,
        long available,
        long lifetimeGranted,
        long lifetimeSpent
) {
    public static BalanceResponse from(TokenAccountEntity account) {
        return new BalanceResponse(
                account.getUserId(),
                account.getBalance(),
                account.getReserved(),
                account.available(),
                account.getLifetimeGranted(),
                account.getLifetimeSpent()
        );
    }
}
