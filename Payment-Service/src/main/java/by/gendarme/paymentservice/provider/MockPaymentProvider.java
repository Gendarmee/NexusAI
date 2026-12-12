package by.gendarme.paymentservice.provider;

import by.gendarme.paymentservice.entity.enums.PaymentProviderType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MockPaymentProvider implements PaymentProvider {

    private final String checkoutBaseUrl;

    public MockPaymentProvider(
            @Value("${nexus.payments.mock-checkout-base-url:http://localhost/checkout/mock}") String checkoutBaseUrl) {
        this.checkoutBaseUrl = checkoutBaseUrl;
    }

    @Override
    public PaymentProviderType type() {
        return PaymentProviderType.MOCK;
    }

    @Override
    public CheckoutResult createCheckout(CheckoutCommand command) {
        return new CheckoutResult(
                "mock_sess_" + command.paymentId(),
                "mock_pi_" + command.paymentId(),
                checkoutBaseUrl + "/" + command.paymentId(),
                null
        );
    }

    @Override
    public WebhookResult parseWebhook(String payload, String signature) {
        throw new UnsupportedOperationException("Mock provider does not accept webhooks");
    }
}
