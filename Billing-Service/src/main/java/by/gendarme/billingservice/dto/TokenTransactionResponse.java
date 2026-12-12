package by.gendarme.billingservice.dto;

import by.gendarme.billingservice.entity.TokenTransactionEntity;

import java.time.Instant;
import java.util.UUID;

public record TokenTransactionResponse(
        UUID id,
        String type,
        long amount,
        long balanceAfter,
        String reason,
        String referenceId,
        Instant createdAt
) {
    public static TokenTransactionResponse from(TokenTransactionEntity entity) {
        return new TokenTransactionResponse(
                entity.getId(),
                entity.getType().name(),
                entity.getAmount(),
                entity.getBalanceAfter(),
                entity.getReason(),
                entity.getReferenceId(),
                entity.getCreatedAt()
        );
    }
}
