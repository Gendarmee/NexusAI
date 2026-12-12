package by.gendarme.paymentservice.provider;

import java.util.UUID;

public record CheckoutCommand(
        UUID paymentId,
        UUID userId,
        String planCode,
        String planName,
        long amountCents,
        String currency,
        String customerEmail,
        String successUrl,
        String cancelUrl,
        String idempotencyKey
) {
}
