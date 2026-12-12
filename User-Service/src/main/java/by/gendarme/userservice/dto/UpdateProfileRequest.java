package by.gendarme.userservice.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 1, max = 120, message = "displayName must be 1..120 characters")
        String displayName,

        @Size(max = 512, message = "avatarUrl is too long")
        @Pattern(regexp = "^$|^https?://.+", message = "avatarUrl must be an http(s) URL")
        String avatarUrl,

        @Size(max = 16, message = "locale is too long")
        String locale,

        @Size(max = 64, message = "timezone is too long")
        String timezone
) {
}
