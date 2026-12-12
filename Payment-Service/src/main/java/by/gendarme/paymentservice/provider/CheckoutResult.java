package by.gendarme.paymentservice.provider;

public record CheckoutResult(
        String providerSessionId,
        String providerPaymentId,
        String checkoutUrl,
        String rawResponse
) {
}
