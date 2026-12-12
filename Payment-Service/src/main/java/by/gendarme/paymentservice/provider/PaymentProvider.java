package by.gendarme.paymentservice.provider;

import by.gendarme.paymentservice.entity.enums.PaymentProviderType;

public interface PaymentProvider {

    PaymentProviderType type();

    default boolean enabled() {
        return true;
    }

    CheckoutResult createCheckout(CheckoutCommand command);

    WebhookResult parseWebhook(String payload, String signature);
}
