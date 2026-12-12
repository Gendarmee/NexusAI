package by.gendarme.userservice.dto;

import java.util.Set;
import java.util.UUID;

public record ApiKeyValidationResponse(
        boolean valid,
        UUID userId,
        UUID keyId,
        String email,
        String displayName,
        Set<String> roles
) {
    public static ApiKeyValidationResponse invalid() {
        return new ApiKeyValidationResponse(false, null, null, null, null, Set.of());
    }
}
