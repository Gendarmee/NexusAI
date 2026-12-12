package by.gendarme.paymentservice.client;

import by.gendarme.paymentservice.dto.PlanDto;
import by.gendarme.paymentservice.dto.SubscriptionDto;
import by.gendarme.paymentservice.exception.NotFoundException;
import by.gendarme.paymentservice.exception.PaymentProviderException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
@RequiredArgsConstructor
public class BillingClient {

    private final RestClient billingRestClient;

    public SubscriptionDto getSubscription(java.util.UUID userId) {
        try {
            return billingRestClient.get()
                    .uri("/internal/billing/subscriptions/{userId}", userId)
                    .retrieve()
                    .body(SubscriptionDto.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                return null;
            }
            throw new PaymentProviderException("Billing service rejected the subscription request", ex);
        } catch (ResourceAccessException ex) {
            throw new PaymentProviderException("Billing service is unavailable", ex);
        }
    }

    public PlanDto getPlan(String code) {
        try {
            PlanDto plan = billingRestClient.get()
                    .uri("/api/v1/plans/{code}", code)
                    .retrieve()
                    .body(PlanDto.class);
            if (plan == null) {
                throw new NotFoundException("Plan not found: " + code);
            }
            if (!plan.active()) {
                throw new IllegalArgumentException("Plan is not available: " + code);
            }
            return plan;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new NotFoundException("Plan not found: " + code);
            }
            throw new PaymentProviderException("Billing service rejected the plan request", ex);
        } catch (ResourceAccessException ex) {
            throw new PaymentProviderException("Billing service is unavailable", ex);
        }
    }
}
