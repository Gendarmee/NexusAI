package by.gendarme.paymentservice.dto;

import java.util.UUID;

public record CheckoutResponse(
        UUID paymentId,
        String provider,
        String status,
        String checkoutUrl,
        long amountCents,
        String currency,
        String planCode,
        String planName
) {
}
