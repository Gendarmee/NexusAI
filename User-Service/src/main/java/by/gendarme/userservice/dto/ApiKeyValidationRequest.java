package by.gendarme.userservice.dto;

import jakarta.validation.constraints.NotBlank;

public record ApiKeyValidationRequest(
        @NotBlank(message = "key is required")
        String key
) {
}
