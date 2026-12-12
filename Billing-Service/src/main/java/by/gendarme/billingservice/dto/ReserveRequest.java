package by.gendarme.billingservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ReserveRequest(
        @NotNull UUID requestId,
        @NotNull UUID userId,
        @Min(0) long estimatedTokens,
        @Size(max = 120) String model,
        boolean free
) {
}
