package by.gendarme.billingservice.dto;

import by.gendarme.billingservice.entity.UsageRecordEntity;

import java.time.Instant;
import java.util.UUID;

public record UsageRecordResponse(
        UUID requestId,
        String model,
        long promptTokens,
        long completionTokens,
        long totalTokens,
        long chargedTokens,
        Long latencyMs,
        String status,
        Instant createdAt
) {
    public static UsageRecordResponse from(UsageRecordEntity entity) {
        return new UsageRecordResponse(
                entity.getRequestId(),
                entity.getModel(),
                entity.getPromptTokens(),
                entity.getCompletionTokens(),
                entity.getTotalTokens(),
                entity.getChargedTokens(),
                entity.getLatencyMs(),
                entity.getStatus().name(),
                entity.getCreatedAt()
        );
    }
}
