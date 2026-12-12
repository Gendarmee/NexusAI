package by.gendarme.gateway.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Set;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ApiKeyValidationResponse(
        boolean valid,
        UUID userId,
        UUID keyId,
        String email,
        String displayName,
        Set<String> roles
) {
}
