package by.gendarme.userservice.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record AdminUpdateRolesRequest(
        @NotEmpty(message = "roles must not be empty")
        Set<String> roles
) {
}
