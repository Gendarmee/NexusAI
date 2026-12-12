package by.gendarme.paymentservice.provider;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MockPaymentProviderTest {

    private final MockPaymentProvider provider = new MockPaymentProvider("http://localhost/checkout/mock");

    @Test
    void createsLocalCheckoutUrl() {
        UUID paymentId = UUID.randomUUID();
        CheckoutResult result = provider.createCheckout(new CheckoutCommand(
                paymentId, UUID.randomUUID(), "PRO", "Pro", 1900, "USD",
                "demo@nexus.local", "http://localhost/billing?status=success",
                "http://localhost/billing?status=cancel", "idem-1"));

        assertThat(result.providerSessionId()).isEqualTo("mock_sess_" + paymentId);
        assertThat(result.checkoutUrl()).isEqualTo("http://localhost/checkout/mock/" + paymentId);
    }
}
