package by.gendarme.billingservice.service;

import by.gendarme.billingservice.dto.BillingOverviewResponse;
import by.gendarme.billingservice.dto.PlanResponse;
import by.gendarme.billingservice.dto.SubscriptionResponse;
import by.gendarme.billingservice.entity.PlanEntity;
import by.gendarme.billingservice.entity.SubscriptionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BillingService {

    private final AccountService accountService;
    private final SubscriptionService subscriptionService;
    private final PlanService planService;

    @Transactional
    public BillingOverviewResponse overview(UUID userId) {
        SubscriptionEntity subscription = subscriptionService.ensureFree(userId);
        PlanEntity plan = planService.getRequired(subscription.getPlanCode());
        Instant to = Instant.now();
        Instant from = to.minus(30, ChronoUnit.DAYS);
        return new BillingOverviewResponse(
                accountService.balance(userId),
                SubscriptionResponse.from(subscription),
                PlanResponse.from(plan),
                accountService.summary(userId, from, to)
        );
    }

    @Transactional
    public SubscriptionResponse cancel(UUID userId) {
        return SubscriptionResponse.from(subscriptionService.cancelAtPeriodEnd(userId));
    }

    @Transactional
    public SubscriptionResponse resume(UUID userId) {
        return SubscriptionResponse.from(subscriptionService.resume(userId));
    }
}
