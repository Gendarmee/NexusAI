package by.gendarme.paymentservice.dto;

public record PaymentProvidersResponse(
        boolean stripeEnabled,
        boolean mockEnabled
) {
}
