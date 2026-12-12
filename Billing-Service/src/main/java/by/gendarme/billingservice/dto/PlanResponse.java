package by.gendarme.billingservice.dto;

import by.gendarme.billingservice.entity.PlanEntity;
import by.gendarme.billingservice.util.JsonList;

import java.util.List;

public record PlanResponse(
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
    public static PlanResponse from(PlanEntity entity) {
        return new PlanResponse(
                entity.getCode(),
                entity.getName(),
                entity.getDescription(),
                entity.getPriceCents(),
                entity.getCurrency(),
                entity.getTokens(),
                entity.getDurationDays(),
                JsonList.parse(entity.getFeatures()),
                entity.isActive(),
                entity.getSortOrder()
        );
    }
}
