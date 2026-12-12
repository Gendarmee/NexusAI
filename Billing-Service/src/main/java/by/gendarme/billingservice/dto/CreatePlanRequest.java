package by.gendarme.billingservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreatePlanRequest(
        @NotBlank
        @Pattern(regexp = "^[A-Z0-9_]{2,32}$", message = "code must contain A-Z, 0-9 and _")
        String code,

        @NotBlank
        @Size(max = 80)
        String name,

        @Size(max = 500)
        String description,

        @Min(0)
        long priceCents,

        @NotBlank
        @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be an ISO-4217 code")
        String currency,

        @Min(0)
        long tokens,

        @Min(1)
        int durationDays,

        List<String> features,

        Boolean active,

        Integer sortOrder
) {
}
