package by.gendarme.chatservice.client;

import java.util.UUID;

public record ReserveResponse(
        UUID reservationId,
        long reservedTokens,
        long available,
        boolean free
) {
}
