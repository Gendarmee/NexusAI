package by.gendarme.userservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateApiKeyRequest(
        @NotBlank(message = "name is required")
        @Size(max = 80, message = "name is too long")
        String name
) {
}
