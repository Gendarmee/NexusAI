package by.gendarme.chatservice.client;

import java.util.UUID;

public record ReserveRequest(
        UUID requestId,
        UUID userId,
        long estimatedTokens,
        String model,
        boolean free
) {
}
