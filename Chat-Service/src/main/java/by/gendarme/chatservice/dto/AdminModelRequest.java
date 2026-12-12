package by.gendarme.chatservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AdminModelRequest(
        @NotBlank @Size(max = 200) String id,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 2000) String description,
        @NotBlank @Size(max = 32) String provider,
        @NotBlank @Size(max = 200) String upstreamModel,
        List<String> capabilities,
        @Min(0) int contextLength,
        @Min(0) double multiplier,
        boolean free,
        boolean enabled,
        @Min(0) double inputPricePerMillion,
        @Min(0) double outputPricePerMillion,
        int sortOrder
) {
}
