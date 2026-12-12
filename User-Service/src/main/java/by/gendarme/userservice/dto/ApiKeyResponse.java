package by.gendarme.userservice.dto;

import by.gendarme.userservice.entity.ApiKeyEntity;

import java.time.Instant;
import java.util.UUID;

public record ApiKeyResponse(
        UUID id,
        String name,
        String prefix,
        String last4,
        Instant createdAt,
        Instant lastUsedAt,
        Instant revokedAt,
        Instant expiresAt
) {
    public static ApiKeyResponse from(ApiKeyEntity entity) {
        return new ApiKeyResponse(
                entity.getId(),
                entity.getName(),
                entity.getPrefix(),
                entity.getLast4(),
                entity.getCreatedAt(),
                entity.getLastUsedAt(),
                entity.getRevokedAt(),
                entity.getExpiresAt()
        );
    }
}
