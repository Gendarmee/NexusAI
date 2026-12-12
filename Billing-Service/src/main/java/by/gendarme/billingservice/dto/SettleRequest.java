package by.gendarme.billingservice.dto;

import by.gendarme.billingservice.entity.enums.UsageStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SettleRequest(
        @Min(0) long promptTokens,
        @Min(0) long completionTokens,
        @Min(0) long chargedTokens,
        @Size(max = 120) String model,
        Long latencyMs,
        @NotNull UsageStatus status
) {
}
