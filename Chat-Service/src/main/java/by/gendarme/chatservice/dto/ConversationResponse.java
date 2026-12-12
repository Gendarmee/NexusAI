package by.gendarme.chatservice.dto;

import by.gendarme.chatservice.entity.ConversationEntity;

import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        String title,
        String model,
        Instant createdAt,
        Instant updatedAt
) {
    public static ConversationResponse from(ConversationEntity entity) {
        return new ConversationResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getModel(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
