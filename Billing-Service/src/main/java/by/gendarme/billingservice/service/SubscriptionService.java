package by.gendarme.billingservice.service;

import by.gendarme.billingservice.entity.PlanEntity;
import by.gendarme.billingservice.entity.SubscriptionEntity;
import by.gendarme.billingservice.entity.enums.SubscriptionStatus;
import by.gendarme.billingservice.exception.NotFoundException;
import by.gendarme.billingservice.repository.SubscriptionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One user has exactly one subscription. A paid plan is a recurring subscription:
 * tokens are a monthly quota that is topped up to the plan quota at the start of
 * every period. A successful checkout either starts a subscription, changes the
 * current plan (a new period starts immediately), or renews the same plan.
 */
@Slf4j
@Service
public class SubscriptionService {

    private static final String PROVIDER_MOCK = "MOCK";

    private final SubscriptionRepository subscriptionRepository;
    private final PlanService planService;
    private final AccountService accountService;
    private final String freePlanCode;

    public SubscriptionService(SubscriptionRepository subscriptionRepository,
                               PlanService planService,
                               AccountService accountService,
                               @Value("${nexus.billing.free-plan-code:FREE}") String freePlanCode) {
        this.subscriptionRepository = subscriptionRepository;
        this.planService = planService;
        this.accountService = accountService;
        this.freePlanCode = freePlanCode;
    }

    @Transactional
    public SubscriptionEntity ensureFree(UUID userId) {
        SubscriptionEntity subscription = subscriptionRepository.findByUserId(userId).orElse(null);
        if (subscription == null) {
            return createFree(userId);
        }
        if (subscription.getStatus() == SubscriptionStatus.ACTIVE) {
            if (subscription.getCurrentPeriodEnd() == null
                    || subscription.getCurrentPeriodEnd().isAfter(Instant.now())) {
                return subscription;
            }
            return renewOrExpire(subscription);
        }
        if (subscription.getStatus() == SubscriptionStatus.EXPIRED
                || subscription.getStatus() == SubscriptionStatus.CANCELED) {
            return downgradeToFree(subscription, "expired");
        }
        // PAST_DUE is shown to the user as-is; Stripe may still recover the payment.
        return subscription;
    }

    private SubscriptionEntity createFree(UUID userId) {
        PlanEntity plan = planService.getRequired(freePlanCode);
        Instant now = Instant.now();
        SubscriptionEntity subscription = subscriptionRepository.save(SubscriptionEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .planCode(plan.getCode())
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(now)
                .currentPeriodEnd(now.plus(plan.getDurationDays(), ChronoUnit.DAYS))
                .cancelAtPeriodEnd(false)
                .build());
        topUpToQuota(userId, plan, "free:" + userId, "FREE_PLAN_GRANT",
                "plan=" + plan.getCode() + ";period=initial");
        log.info("Created free subscription for user {}", userId);
        return subscription;
    }

    /**
     * Called when a checkout payment succeeds.
     *
     * <ul>
     *   <li>no active paid plan: start a subscription;</li>
     *   <li>same plan: renew the current period;</li>
     *   <li>another plan: change plan and start a new period immediately.</li>
     * </ul>
     */
    @Transactional
    public SubscriptionEntity activatePaid(UUID userId,
                                           String planCode,
                                           String provider,
                                           String providerSubscriptionId,
                                           UUID paymentId) {
        PlanEntity plan = planService.getRequired(planCode);
        SubscriptionEntity subscription = subscriptionRepository.findByUserId(userId)
                .orElseGet(() -> SubscriptionEntity.builder()
                        .id(UUID.randomUUID())
                        .userId(userId)
                        .build());

        String reference = "payment:" + paymentId;
        if (accountService.isReferenceApplied(reference)) {
            return subscription;
        }

        Instant now = Instant.now();
        boolean active = subscription.getStatus() == SubscriptionStatus.ACTIVE
                && subscription.getCurrentPeriodEnd() != null
                && subscription.getCurrentPeriodEnd().isAfter(now);
        boolean samePlan = active && plan.getCode().equals(subscription.getPlanCode());
        String oldPlan = subscription.getPlanCode();

        Instant periodStart;
        String reason;
        if (samePlan) {
            periodStart = subscription.getCurrentPeriodEnd().isAfter(now)
                    ? subscription.getCurrentPeriodEnd() : now;
            reason = "SUBSCRIPTION_RENEWAL";
        } else if (active) {
            periodStart = now;
            reason = "PLAN_CHANGE";
        } else {
            periodStart = now;
            reason = "SUBSCRIPTION_START";
        }

        subscription.setPlanCode(plan.getCode());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setProvider(provider);
        subscription.setProviderSubscriptionId(providerSubscriptionId);
        subscription.setCurrentPeriodStart(periodStart);
        subscription.setCurrentPeriodEnd(periodStart.plus(plan.getDurationDays(), ChronoUnit.DAYS));
        subscription.setCancelAtPeriodEnd(false);
        SubscriptionEntity saved = subscriptionRepository.save(subscription);

        String metadata = "plan=" + plan.getCode() + ";provider=" + provider
                + ";reason=" + reason
                + (oldPlan == null || oldPlan.equals(plan.getCode()) ? "" : ";from=" + oldPlan);
        topUpToQuota(userId, plan, reference, reason, metadata);
        log.info("Applied {} for user {}: {} -> {} (payment {})",
                reason, userId, oldPlan, plan.getCode(), paymentId);
        return saved;
    }

    @Transactional
    public SubscriptionEntity cancelAtPeriodEnd(UUID userId) {
        SubscriptionEntity subscription = subscriptionRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Subscription not found for user: " + userId));
        subscription.setCancelAtPeriodEnd(true);
        return subscriptionRepository.save(subscription);
    }

    @Transactional
    public SubscriptionEntity resume(UUID userId) {
        SubscriptionEntity subscription = subscriptionRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Subscription not found for user: " + userId));
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new IllegalArgumentException("Only an active subscription can resume auto-renewal");
        }
        subscription.setCancelAtPeriodEnd(false);
        return subscriptionRepository.save(subscription);
    }

    @Transactional(readOnly = true)
    public Optional<SubscriptionEntity> find(UUID userId) {
        return subscriptionRepository.findByUserId(userId);
    }

    @Transactional(readOnly = true)
    public SubscriptionEntity getRequired(UUID userId) {
        return subscriptionRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Subscription not found for user: " + userId));
    }

    @Transactional(readOnly = true)
    public long countActive() {
        return subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE);
    }

    /**
     * Renewal job. Free plans and mock paid plans renew automatically. Stripe
     * subscriptions wait for an invoice.paid webhook; if the period is already
     * over and no payment arrived, they become PAST_DUE. Cancelled subscriptions
     * fall back to FREE after the paid period ends.
     */
    @Transactional
    public int renewDue() {
        List<SubscriptionEntity> due = subscriptionRepository
                .findByStatusAndCurrentPeriodEndBefore(SubscriptionStatus.ACTIVE, Instant.now());
        int renewed = 0;
        for (SubscriptionEntity subscription : due) {
            SubscriptionEntity result = renewOrExpire(subscription);
            if (result.getStatus() == SubscriptionStatus.ACTIVE) {
                renewed++;
            }
        }
        if (renewed > 0) {
            log.info("Renewed {} subscription(s)", renewed);
        }
        return renewed;
    }

    /**
     * Used by the internal test/admin hook to force a renewal check for one user.
     */
    @Transactional
    public SubscriptionEntity refresh(UUID userId) {
        SubscriptionEntity subscription = subscriptionRepository.findByUserId(userId)
                .orElseGet(() -> createFree(userId));
        if (subscription.getStatus() == SubscriptionStatus.ACTIVE
                && subscription.getCurrentPeriodEnd() != null
                && !subscription.getCurrentPeriodEnd().isAfter(Instant.now())) {
            return renewOrExpire(subscription);
        }
        return subscription;
    }

    private SubscriptionEntity renewOrExpire(SubscriptionEntity subscription) {
        PlanEntity plan = planService.getRequired(subscription.getPlanCode());
        if (subscription.isCancelAtPeriodEnd()) {
            return downgradeToFree(subscription, "canceled");
        }
        if (plan.getPriceCents() == 0) {
            Instant oldEnd = subscription.getCurrentPeriodEnd();
            Instant start = oldEnd == null || oldEnd.isBefore(Instant.now()) ? Instant.now() : oldEnd;
            subscription.setCurrentPeriodStart(start);
            subscription.setCurrentPeriodEnd(start.plus(plan.getDurationDays(), ChronoUnit.DAYS));
            subscriptionRepository.save(subscription);
            topUpToQuota(subscription.getUserId(), plan,
                    "renew:" + subscription.getId() + ":" + start.toEpochMilli(),
                    "SUBSCRIPTION_RENEWAL", "plan=" + plan.getCode() + ";period=free");
            return subscription;
        }
        if (PROVIDER_MOCK.equalsIgnoreCase(subscription.getProvider())) {
            Instant now = Instant.now();
            subscription.setCurrentPeriodStart(now);
            subscription.setCurrentPeriodEnd(now.plus(plan.getDurationDays(), ChronoUnit.DAYS));
            subscriptionRepository.save(subscription);
            topUpToQuota(subscription.getUserId(), plan,
                    "renew:" + subscription.getId() + ":" + now.toEpochMilli(),
                    "SUBSCRIPTION_RENEWAL", "plan=" + plan.getCode() + ";provider=MOCK");
            log.info("Auto-renewed mock subscription {} for user {}", subscription.getId(), subscription.getUserId());
            return subscription;
        }
        subscription.setStatus(SubscriptionStatus.PAST_DUE);
        subscriptionRepository.save(subscription);
        log.warn("Subscription {} is past due; waiting for provider payment", subscription.getId());
        return subscription;
    }

    private SubscriptionEntity downgradeToFree(SubscriptionEntity subscription, String reason) {
        PlanEntity free = planService.getRequired(freePlanCode);
        Instant now = Instant.now();
        String oldPlan = subscription.getPlanCode();
        subscription.setPlanCode(free.getCode());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setProvider(null);
        subscription.setProviderSubscriptionId(null);
        subscription.setCurrentPeriodStart(now);
        subscription.setCurrentPeriodEnd(now.plus(free.getDurationDays(), ChronoUnit.DAYS));
        subscription.setCancelAtPeriodEnd(false);
        subscriptionRepository.save(subscription);
        topUpToQuota(subscription.getUserId(), free,
                "downgrade-free:" + subscription.getId() + ":" + now.toEpochMilli(),
                "PLAN_DOWNGRADE", "from=" + oldPlan + ";reason=" + reason);
        log.info("Subscription {} downgraded from {} to FREE ({})",
                subscription.getId(), oldPlan, reason);
        return subscription;
    }

    /**
     * Subscription quota is not a pile of purchased tokens: each period tops the
     * available balance up to the plan quota, never above it.
     */
    private long topUpToQuota(UUID userId, PlanEntity plan, String reference,
                              String reason, String metadata) {
        long available = accountService.balance(userId).available();
        long grant = Math.max(0, plan.getTokens() - available);
        if (grant == 0) {
            log.debug("No quota top-up for user {}: available {} >= plan quota {}",
                    userId, available, plan.getTokens());
            return 0;
        }
        return accountService.credit(userId, grant, reason, reference, metadata);
    }
}
