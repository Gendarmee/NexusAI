package by.gendarme.paymentservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PlanDto(
        String code,
        String name,
        String description,
        long priceCents,
        String currency,
        long tokens,
        int durationDays,
        List<String> features,
        boolean active,
        int sortOrder
) {
}
