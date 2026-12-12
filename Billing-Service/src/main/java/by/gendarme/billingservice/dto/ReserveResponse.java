package by.gendarme.billingservice.dto;

import java.util.UUID;

public record ReserveResponse(
        UUID reservationId,
        long reservedTokens,
        long available,
        boolean free
) {
}
