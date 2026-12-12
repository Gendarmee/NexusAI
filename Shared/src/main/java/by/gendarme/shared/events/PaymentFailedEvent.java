package by.gendarme.shared.events;

import java.util.UUID;

public record PaymentFailedEvent(
        UUID eventId,
        UUID paymentId,
        UUID userId,
        String planCode,
        String reason,
        long occurredAt
) {
}
