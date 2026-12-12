package by.gendarme.paymentservice.provider;

import by.gendarme.paymentservice.entity.enums.PaymentProviderType;
import by.gendarme.paymentservice.exception.PaymentProviderException;
import by.gendarme.paymentservice.exception.WebhookVerificationException;
import com.stripe.StripeClient;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.Invoice;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class StripePaymentProvider implements PaymentProvider {

    private final boolean enabled;
    private final String webhookSecret;
    private final StripeClient stripeClient;

    public StripePaymentProvider(
            @Value("${stripe.enabled:false}") boolean enabled,
            @Value("${stripe.secret-key:}") String secretKey,
            @Value("${stripe.webhook-secret:}") String webhookSecret) {
        this.enabled = enabled && secretKey != null && !secretKey.isBlank();
        this.webhookSecret = webhookSecret;
        this.stripeClient = this.enabled ? new StripeClient(secretKey) : null;
    }

    @Override
    public PaymentProviderType type() {
        return PaymentProviderType.STRIPE;
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public CheckoutResult createCheckout(CheckoutCommand command) {
        if (!enabled) {
            throw new PaymentProviderException(
                    "Stripe is disabled. Set STRIPE_ENABLED=true and STRIPE_SECRET_KEY to use it.");
        }
        try {
            SessionCreateParams.LineItem.PriceData.ProductData productData =
                    SessionCreateParams.LineItem.PriceData.ProductData.builder()
                            .setName(command.planName())
                            .setDescription("NexusAI " + command.planCode() + " plan")
                            .build();

            SessionCreateParams.LineItem.PriceData priceData =
                    SessionCreateParams.LineItem.PriceData.builder()
                            .setCurrency(command.currency().toLowerCase())
                            .setUnitAmount(command.amountCents())
                            .setProductData(productData)
                            .setRecurring(SessionCreateParams.LineItem.PriceData.Recurring.builder()
                                    .setInterval(SessionCreateParams.LineItem.PriceData.Recurring.Interval.MONTH)
                                    .build())
                            .build();

            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                    .setSuccessUrl(command.successUrl())
                    .setCancelUrl(command.cancelUrl())
                    .setCustomerEmail(command.customerEmail())
                    .putAllMetadata(Map.of(
                            "paymentId", command.paymentId().toString(),
                            "userId", command.userId().toString(),
                            "planCode", command.planCode()))
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(priceData)
                            .build())
                    .build();

            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey(command.idempotencyKey())
                    .build();

            Session session = stripeClient.v1().checkout().sessions().create(params, options);
            String providerPaymentId = session.getSubscription() != null
                    ? session.getSubscription() : session.getPaymentIntent();
            return new CheckoutResult(session.getId(), providerPaymentId,
                    session.getUrl(), session.toJson());
        } catch (StripeException ex) {
            throw new PaymentProviderException("Stripe checkout creation failed", ex);
        }
    }

    @Override
    public WebhookResult parseWebhook(String payload, String signature) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new WebhookVerificationException("Stripe webhook secret is not configured");
        }
        try {
            Event event = Webhook.constructEvent(payload, signature, webhookSecret);
            StripeObject data = event.getDataObjectDeserializer().getObject().orElse(null);
            if (data == null) {
                try {
                    data = event.getDataObjectDeserializer().deserializeUnsafe();
                } catch (Exception ex) {
                    data = null;
                }
            }

            if (data instanceof Session session) {
                Map<String, String> metadata = session.getMetadata() == null
                        ? Map.of() : session.getMetadata();
                boolean success = ("checkout.session.completed".equals(event.getType())
                        || "checkout.session.async_payment_succeeded".equals(event.getType()))
                        && ("paid".equals(session.getPaymentStatus())
                        || "no_payment_required".equals(session.getPaymentStatus()));
                boolean failed = "checkout.session.expired".equals(event.getType())
                        || "checkout.session.async_payment_failed".equals(event.getType());
                return new WebhookResult(
                        event.getId(),
                        event.getType(),
                        parseUuid(metadata.get("paymentId")),
                        parseUuid(metadata.get("userId")),
                        metadata.get("planCode"),
                        session.getId(),
                        session.getSubscription() != null ? session.getSubscription() : session.getPaymentIntent(),
                        success,
                        failed ? "Checkout session " + event.getType() : null,
                        payload
                );
            }

            if (data instanceof Invoice invoice) {
                boolean paid = "invoice.paid".equals(event.getType())
                        || "invoice.payment_succeeded".equals(event.getType());
                boolean failed = "invoice.payment_failed".equals(event.getType());
                return new WebhookResult(
                        event.getId(),
                        event.getType(),
                        null,
                        null,
                        null,
                        null,
                        invoice.getParent() != null
                                && invoice.getParent().getSubscriptionDetails() != null
                                ? invoice.getParent().getSubscriptionDetails().getSubscription()
                                : null,
                        paid,
                        failed ? "Invoice payment failed" : paid ? null : "ignored:" + event.getType(),
                        payload
                );
            }

            if (data instanceof PaymentIntent intent) {
                Map<String, String> metadata = intent.getMetadata() == null
                        ? Map.of() : new HashMap<>(intent.getMetadata());
                boolean failed = "payment_intent.payment_failed".equals(event.getType());
                String reason = intent.getLastPaymentError() == null
                        ? event.getType()
                        : intent.getLastPaymentError().getMessage();
                return new WebhookResult(
                        event.getId(),
                        event.getType(),
                        parseUuid(metadata.get("paymentId")),
                        parseUuid(metadata.get("userId")),
                        metadata.get("planCode"),
                        null,
                        intent.getId(),
                        false,
                        failed ? reason : "ignored:" + event.getType(),
                        payload
                );
            }

            return new WebhookResult(event.getId(), event.getType(), null, null, null,
                    null, null, false, "ignored:" + event.getType(), payload);
        } catch (SignatureVerificationException ex) {
            throw new WebhookVerificationException("Invalid Stripe webhook signature", ex);
        } catch (Exception ex) {
            throw new WebhookVerificationException("Cannot parse Stripe webhook", ex);
        }
    }

    private UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
