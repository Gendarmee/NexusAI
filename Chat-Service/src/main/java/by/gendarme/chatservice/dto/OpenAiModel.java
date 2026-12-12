package by.gendarme.chatservice.dto;

import by.gendarme.chatservice.entity.ModelEntity;

import java.util.List;

public record OpenAiModel(
        String id,
        String object,
        long created,
        String owned_by,
        List<String> capabilities,
        int context_length,
        boolean free
) {
    public static OpenAiModel from(ModelEntity entity) {
        return new OpenAiModel(
                entity.getId(),
                "model",
                entity.getCreatedAt() == null ? 0 : entity.getCreatedAt().getEpochSecond(),
                entity.getProvider().toLowerCase(),
                entity.capabilityList(),
                entity.getContextLength(),
                entity.isFree()
        );
    }

    public static OpenAiModel from(ModelView view) {
        return new OpenAiModel(
                view.id(),
                "model",
                0,
                view.provider().toLowerCase(),
                view.capabilities(),
                view.contextLength(),
                view.free()
        );
    }
}
