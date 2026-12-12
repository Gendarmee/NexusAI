package by.gendarme.billingservice.config;

import by.gendarme.billingservice.entity.enums.ReservationStatus;
import by.gendarme.billingservice.entity.enums.SubscriptionStatus;
import by.gendarme.billingservice.repository.ReservationRepository;
import by.gendarme.billingservice.repository.SubscriptionRepository;
import by.gendarme.billingservice.repository.TokenAccountRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BillingMetricsConfig {

    @Bean
    public Gauge totalBalanceGauge(TokenAccountRepository repository, MeterRegistry registry) {
        return Gauge.builder("nexus_billing_total_balance_tokens", repository,
                        repo -> (double) repo.sumBalance())
                .description("Sum of token balances across all accounts")
                .register(registry);
    }

    @Bean
    public Gauge totalAvailableGauge(TokenAccountRepository repository, MeterRegistry registry) {
        return Gauge.builder("nexus_billing_total_available_tokens", repository,
                        repo -> (double) repo.sumAvailable())
                .description("Sum of available (unreserved) token balances")
                .register(registry);
    }

    @Bean
    public Gauge activeSubscriptionsGauge(SubscriptionRepository repository, MeterRegistry registry) {
        return Gauge.builder("nexus_billing_active_subscriptions", repository,
                        repo -> (double) repo.countByStatus(SubscriptionStatus.ACTIVE))
                .description("Number of active subscriptions")
                .register(registry);
    }

    @Bean
    public Gauge activeReservationsGauge(ReservationRepository repository, MeterRegistry registry) {
        return Gauge.builder("nexus_billing_active_reservations", repository,
                        repo -> (double) repo.countByStatus(ReservationStatus.RESERVED))
                .description("Number of currently reserved token requests")
                .register(registry);
    }
}
