package by.gendarme.billingservice.config;

import by.gendarme.billingservice.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingScheduler {

    private final SubscriptionService subscriptionService;

    @Scheduled(cron = "${nexus.billing.renewal-cron:0 5 * * * *}")
    public void renewSubscriptions() {
        try {
            subscriptionService.renewDue();
        } catch (Exception ex) {
            log.error("Subscription renewal job failed", ex);
        }
    }
}
