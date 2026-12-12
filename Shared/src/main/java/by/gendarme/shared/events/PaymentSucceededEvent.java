package by.gendarme.shared.events;

import java.util.UUID;

public record PaymentSucceededEvent(
        UUID eventId,
        UUID paymentId,
        UUID userId,
        String planCode,
        long amount,
        String currency,
        String provider,
        String providerPaymentId,
        long occurredAt
) {
}
