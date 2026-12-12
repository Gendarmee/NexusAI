package by.gendarme.paymentservice.dto;

import by.gendarme.paymentservice.entity.enums.PaymentProviderType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCheckoutRequest(
        @NotBlank(message = "planCode is required")
        @Size(max = 32)
        String planCode,

        PaymentProviderType provider,

        @Size(max = 120)
        String idempotencyKey,

        Boolean renewal
) {
}
