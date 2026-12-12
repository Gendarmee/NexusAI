package by.gendarme.billingservice.dto;

import by.gendarme.billingservice.entity.SubscriptionEntity;

import java.time.Instant;

public record SubscriptionResponse(
        String planCode,
        String status,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        boolean cancelAtPeriodEnd,
        String provider,
        boolean autoRenew
) {
    public static SubscriptionResponse from(SubscriptionEntity entity) {
        return new SubscriptionResponse(
                entity.getPlanCode(),
                entity.getStatus().name(),
                entity.getCurrentPeriodStart(),
                entity.getCurrentPeriodEnd(),
                entity.isCancelAtPeriodEnd(),
                entity.getProvider(),
                entity.getStatus() == by.gendarme.billingservice.entity.enums.SubscriptionStatus.ACTIVE
                        && !entity.isCancelAtPeriodEnd()
        );
    }
}
