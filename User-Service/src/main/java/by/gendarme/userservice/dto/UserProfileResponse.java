package by.gendarme.userservice.dto;

import by.gendarme.userservice.entity.UserProfileEntity;

import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record UserProfileResponse(
        UUID id,
        String email,
        String displayName,
        String avatarUrl,
        String locale,
        String timezone,
        Set<String> roles,
        boolean active,
        Instant createdAt,
        Instant lastSeenAt
) {
    public static UserProfileResponse from(UserProfileEntity entity) {
        Set<String> roles = entity.getRoles() == null || entity.getRoles().isBlank()
                ? Set.of("USER")
                : Arrays.stream(entity.getRoles().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toSet());
        return new UserProfileResponse(
                entity.getId(),
                entity.getEmail(),
                entity.getDisplayName(),
                entity.getAvatarUrl(),
                entity.getLocale(),
                entity.getTimezone(),
                roles,
                entity.isActive(),
                entity.getCreatedAt(),
                entity.getLastSeenAt()
        );
    }
}
