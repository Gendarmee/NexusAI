package by.gendarme.shared.events;

import java.util.UUID;

/**
 * Published by User-Service the first time a Keycloak identity is seen.
 */
public record UserCreatedEvent(
        UUID eventId,
        UUID userId,
        String email,
        String displayName,
        long occurredAt
) {
    public static UserCreatedEvent of(UUID userId, String email, String displayName) {
        return new UserCreatedEvent(UUID.randomUUID(), userId, email, displayName, System.currentTimeMillis());
    }
}
