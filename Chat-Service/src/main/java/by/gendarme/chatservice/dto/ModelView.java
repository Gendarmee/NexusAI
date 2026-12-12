package by.gendarme.chatservice.dto;

import by.gendarme.chatservice.entity.ModelEntity;

import java.util.List;

public record ModelView(
        String id,
        String name,
        String description,
        String provider,
        List<String> capabilities,
        int contextLength,
        double multiplier,
        boolean free,
        boolean enabled,
        double inputPricePerMillion,
        double outputPricePerMillion,
        int sortOrder
) {
    public static ModelView from(ModelEntity entity) {
        return new ModelView(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getProvider(),
                entity.capabilityList(),
                entity.getContextLength(),
                entity.getMultiplier(),
                entity.isFree(),
                entity.isEnabled(),
                entity.getInputPricePerMillion(),
                entity.getOutputPricePerMillion(),
                entity.getSortOrder()
        );
    }
}
