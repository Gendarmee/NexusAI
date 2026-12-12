package by.gendarme.chatservice.dto;

import by.gendarme.chatservice.entity.MessageEntity;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        String role,
        Object content,
        String model,
        long promptTokens,
        long completionTokens,
        String status,
        Instant createdAt
) {
    public static MessageResponse from(MessageEntity entity, Object content) {
        return new MessageResponse(
                entity.getId(),
                entity.getRole(),
                content,
                entity.getModel(),
                entity.getPromptTokens(),
                entity.getCompletionTokens(),
                entity.getStatus(),
                entity.getCreatedAt()
        );
    }
}
