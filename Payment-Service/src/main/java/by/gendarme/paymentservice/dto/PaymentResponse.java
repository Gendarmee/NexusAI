package by.gendarme.paymentservice.dto;

import by.gendarme.paymentservice.entity.PaymentEntity;

import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        String planCode,
        String provider,
        String status,
        long amountCents,
        String currency,
        String checkoutUrl,
        Instant createdAt,
        Instant completedAt
) {
    public static PaymentResponse from(PaymentEntity entity) {
        return new PaymentResponse(
                entity.getId(),
                entity.getPlanCode(),
                entity.getProvider(),
                entity.getStatus().name(),
                entity.getAmountCents(),
                entity.getCurrency(),
                entity.getCheckoutUrl(),
                entity.getCreatedAt(),
                entity.getCompletedAt()
        );
    }
}
