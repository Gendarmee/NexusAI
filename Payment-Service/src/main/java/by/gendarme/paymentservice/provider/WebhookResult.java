package by.gendarme.paymentservice.provider;

import java.util.UUID;

public record WebhookResult(
        String eventId,
        String eventType,
        UUID paymentId,
        UUID userId,
        String planCode,
        String providerSessionId,
        String providerPaymentId,
        boolean succeeded,
        String failureReason,
        String rawPayload
) {
}
