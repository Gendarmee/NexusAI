package by.gendarme.userservice.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * The full key is returned exactly once, at creation time.
 */
public record CreatedApiKeyResponse(
        UUID id,
        String name,
        String key,
        String prefix,
        String last4,
        Instant createdAt
) {
}
