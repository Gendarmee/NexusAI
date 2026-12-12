package by.gendarme.paymentservice.service;

import by.gendarme.paymentservice.client.BillingClient;
import by.gendarme.paymentservice.dto.CheckoutResponse;
import by.gendarme.paymentservice.dto.CreateCheckoutRequest;
import by.gendarme.paymentservice.dto.PaymentProvidersResponse;
import by.gendarme.paymentservice.dto.PaymentResponse;
import by.gendarme.paymentservice.dto.PlanDto;
import by.gendarme.paymentservice.dto.SubscriptionDto;
import by.gendarme.paymentservice.entity.OutboxEventEntity;
import by.gendarme.paymentservice.entity.PaymentEntity;
import by.gendarme.paymentservice.entity.PaymentEventEntity;
import by.gendarme.paymentservice.entity.enums.OutboxStatus;
import by.gendarme.paymentservice.entity.enums.PaymentProviderType;
import by.gendarme.paymentservice.entity.enums.PaymentStatus;
import by.gendarme.paymentservice.exception.ConflictException;
import by.gendarme.paymentservice.exception.NotFoundException;
import by.gendarme.paymentservice.exception.PaymentProviderException;
import by.gendarme.paymentservice.provider.CheckoutCommand;
import by.gendarme.paymentservice.provider.CheckoutResult;
import by.gendarme.paymentservice.provider.PaymentProvider;
import by.gendarme.paymentservice.provider.PaymentProviderFactory;
import by.gendarme.paymentservice.provider.WebhookResult;
import by.gendarme.paymentservice.repository.OutboxEventRepository;
import by.gendarme.paymentservice.repository.PaymentEventRepository;
import by.gendarme.paymentservice.repository.PaymentRepository;
import by.gendarme.paymentservice.security.UserContext;
import by.gendarme.shared.events.EventTypes;
import by.gendarme.shared.events.PaymentFailedEvent;
import by.gendarme.shared.events.PaymentSucceededEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final PaymentProviderFactory providerFactory;
    private final BillingClient billingClient;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;
    private final String successUrl;
    private final String cancelUrl;
    private final String defaultCurrency;

    public PaymentService(PaymentRepository paymentRepository,
                          PaymentEventRepository paymentEventRepository,
                          OutboxEventRepository outboxEventRepository,
                          PaymentProviderFactory providerFactory,
                          BillingClient billingClient,
                          ObjectMapper objectMapper,
                          MeterRegistry meterRegistry,
                          @Value("${nexus.payments.success-url}") String successUrl,
                          @Value("${nexus.payments.cancel-url}") String cancelUrl,
                          @Value("${nexus.payments.currency:USD}") String defaultCurrency) {
        this.paymentRepository = paymentRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.providerFactory = providerFactory;
        this.billingClient = billingClient;
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;
        this.successUrl = successUrl;
        this.cancelUrl = cancelUrl;
        this.defaultCurrency = defaultCurrency;
    }

    public PaymentProvidersResponse providers() {
        return new PaymentProvidersResponse(
                providerFactory.enabled(PaymentProviderType.STRIPE),
                providerFactory.enabled(PaymentProviderType.MOCK)
        );
    }

    @Transactional
    public CheckoutResponse createCheckout(UserContext user, CreateCheckoutRequest request) {
        String idempotencyKey = request.idempotencyKey() == null || request.idempotencyKey().isBlank()
                ? UUID.randomUUID().toString()
                : request.idempotencyKey().trim();

        var existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            PaymentEntity payment = existing.get();
            return new CheckoutResponse(payment.getId(), payment.getProvider(),
                    payment.getStatus().name(), payment.getCheckoutUrl(),
                    payment.getAmountCents(), payment.getCurrency(), payment.getPlanCode(),
                    planName(payment));
        }

        PlanDto plan = billingClient.getPlan(request.planCode());
        if (plan.priceCents() <= 0) {
            throw new IllegalArgumentException(
                    "Free plan is assigned automatically and cannot be purchased");
        }

        SubscriptionDto current = billingClient.getSubscription(user.userId());
        boolean active = current != null && "ACTIVE".equals(current.status());
        boolean renewal = Boolean.TRUE.equals(request.renewal());
        if (active && plan.code().equals(current.planCode()) && !renewal) {
            throw new ConflictException(current.cancelAtPeriodEnd()
                    ? "This plan is active but auto-renewal is off. Resume auto-renewal instead of paying again."
                    : "This plan is already active. Change the plan or manage auto-renewal instead of paying again.");
        }

        PaymentProviderType providerType = request.provider() == null
                ? PaymentProviderType.MOCK
                : request.provider();
        PaymentProvider provider = providerFactory.get(providerType);

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("planName", plan.name());
        metadata.put("planTokens", plan.tokens());
        metadata.put("durationDays", plan.durationDays());
        if (active && !plan.code().equals(current.planCode())) {
            metadata.put("changeFrom", current.planCode());
        }
        if (renewal) {
            metadata.put("renewal", true);
        }

        PaymentEntity payment = PaymentEntity.builder()
                .id(UUID.randomUUID())
                .userId(user.userId())
                .planCode(plan.code())
                .provider(providerType.name())
                .status(PaymentStatus.CREATED)
                .amountCents(plan.priceCents())
                .currency(plan.currency() == null ? defaultCurrency : plan.currency())
                .idempotencyKey(idempotencyKey)
                .metadata(objectMapper.writeValueAsString(metadata))
                .build();
        paymentRepository.save(payment);

        try {
            CheckoutResult result = provider.createCheckout(new CheckoutCommand(
                    payment.getId(),
                    user.userId(),
                    plan.code(),
                    plan.name(),
                    payment.getAmountCents(),
                    payment.getCurrency(),
                    user.email(),
                    successUrl,
                    cancelUrl,
                    idempotencyKey
            ));
            payment.setProviderSessionId(result.providerSessionId());
            payment.setProviderPaymentId(result.providerPaymentId());
            payment.setCheckoutUrl(result.checkoutUrl());
            payment.setStatus(PaymentStatus.PENDING);
            paymentRepository.save(payment);

            return new CheckoutResponse(payment.getId(), payment.getProvider(),
                    payment.getStatus().name(), payment.getCheckoutUrl(),
                    payment.getAmountCents(), payment.getCurrency(), payment.getPlanCode(), plan.name());
        } catch (RuntimeException ex) {
            payment.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(payment);
            throw ex;
        }
    }

    @Transactional
    public void handleStripeWebhook(String payload, String signature) {
        WebhookResult result = providerFactory.get(PaymentProviderType.STRIPE)
                .parseWebhook(payload, signature);

        if (result.eventId() == null || result.eventId().isBlank()) {
            log.warn("Ignoring Stripe webhook without event id");
            return;
        }
        if (paymentEventRepository.existsByEventId(result.eventId())) {
            log.debug("Stripe webhook {} already processed", result.eventId());
            return;
        }

        if (result.eventType() != null && result.eventType().startsWith("invoice.")) {
            handleStripeInvoice(result);
            return;
        }

        PaymentEntity payment = findPayment(result);
        if (payment == null) {
            log.warn("Stripe webhook {} does not match a local payment", result.eventId());
            return;
        }

        if (result.failureReason() != null && result.failureReason().startsWith("ignored:")) {
            log.debug("Ignoring Stripe event type {}", result.eventType());
            return;
        }

        if (result.succeeded()) {
            markSucceeded(payment, result);
        } else {
            markFailed(payment, result.failureReason() == null ? result.eventType() : result.failureReason());
        }

        paymentEventRepository.save(PaymentEventEntity.builder()
                .id(UUID.randomUUID())
                .paymentId(payment.getId())
                .eventId(result.eventId())
                .eventType(result.eventType())
                .payload(result.rawPayload())
                .build());
    }

    @Transactional
    public PaymentResponse completeMock(UserContext user, UUID paymentId) {
        PaymentEntity payment = paymentRepository.findByIdAndUserId(paymentId, user.userId())
                .orElseThrow(() -> new NotFoundException("Payment not found: " + paymentId));
        if (!PaymentProviderType.MOCK.name().equals(payment.getProvider())) {
            throw new IllegalArgumentException("Only mock payments can be completed manually");
        }
        if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
            return PaymentResponse.from(payment);
        }
        if (payment.getStatus() == PaymentStatus.CANCELED || payment.getStatus() == PaymentStatus.FAILED) {
            throw new IllegalArgumentException("Payment is already " + payment.getStatus());
        }

        String eventId = "mock:" + payment.getId();
        if (!paymentEventRepository.existsByEventId(eventId)) {
            markSucceeded(payment, new WebhookResult(eventId, "mock.completed",
                    payment.getId(), user.userId(), payment.getPlanCode(),
                    payment.getProviderSessionId(), payment.getProviderPaymentId(), true, null, null));
            paymentEventRepository.save(PaymentEventEntity.builder()
                    .id(UUID.randomUUID())
                    .paymentId(payment.getId())
                    .eventId(eventId)
                    .eventType("mock.completed")
                    .payload(null)
                    .build());
        }
        return PaymentResponse.from(payment);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> history(UUID userId, Pageable pageable) {
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> adminHistory(Pageable pageable) {
        return paymentRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(UUID userId, UUID paymentId) {
        return PaymentResponse.from(paymentRepository.findByIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new NotFoundException("Payment not found: " + paymentId)));
    }

    @Transactional
    public PaymentResponse cancel(UUID userId, UUID paymentId) {
        PaymentEntity payment = paymentRepository.findByIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new NotFoundException("Payment not found: " + paymentId));
        if (payment.getStatus() == PaymentStatus.CREATED || payment.getStatus() == PaymentStatus.PENDING) {
            payment.setStatus(PaymentStatus.CANCELED);
            paymentRepository.save(payment);
        }
        return PaymentResponse.from(payment);
    }

    /**
     * A recurring Stripe subscription sends invoice.paid for every renewal.
     * The first checkout payment already stores the Stripe subscription id, so
     * we create a separate local payment for the renewal and let the normal
     * outbox -> Billing path extend the subscription and top up the quota.
     */
    private void handleStripeInvoice(WebhookResult result) {
        if (!result.succeeded() || result.providerPaymentId() == null) {
            log.debug("Ignoring non-paid Stripe invoice event {}", result.eventType());
            return;
        }
        String invoiceId = extractInvoiceId(result.rawPayload());
        String idempotencyKey = "stripe-invoice:"
                + (invoiceId == null || invoiceId.isBlank() ? result.eventId() : invoiceId);
        if (paymentRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            log.debug("Stripe invoice {} already applied", invoiceId);
            return;
        }

        PaymentEntity source = paymentRepository
                .findByProviderPaymentId(result.providerPaymentId())
                .orElse(null);
        if (source == null) {
            log.warn("Stripe invoice {} references unknown subscription {}",
                    invoiceId, result.providerPaymentId());
            return;
        }

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("renewal", true);
        if (invoiceId != null) {
            metadata.put("invoiceId", invoiceId);
        }

        PaymentEntity renewal = PaymentEntity.builder()
                .id(UUID.randomUUID())
                .userId(source.getUserId())
                .planCode(source.getPlanCode())
                .provider(PaymentProviderType.STRIPE.name())
                .status(PaymentStatus.CREATED)
                .amountCents(source.getAmountCents())
                .currency(source.getCurrency())
                .providerPaymentId(result.providerPaymentId())
                .idempotencyKey(idempotencyKey)
                .metadata(objectMapper.writeValueAsString(metadata))
                .build();
        paymentRepository.save(renewal);

        markSucceeded(renewal, new WebhookResult(
                result.eventId() + "-renewal",
                result.eventType(),
                renewal.getId(),
                source.getUserId(),
                source.getPlanCode(),
                null,
                result.providerPaymentId(),
                true,
                null,
                result.rawPayload()
        ));

        paymentEventRepository.save(PaymentEventEntity.builder()
                .id(UUID.randomUUID())
                .paymentId(renewal.getId())
                .eventId(result.eventId())
                .eventType(result.eventType())
                .payload(result.rawPayload())
                .build());
        log.info("Recorded Stripe renewal invoice {} for user {} plan {}",
                invoiceId, source.getUserId(), source.getPlanCode());
    }

    private String extractInvoiceId(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(payload).path("data").path("object").path("id").asString(null);
        } catch (Exception ex) {
            return null;
        }
    }

    private PaymentEntity findPayment(WebhookResult result) {
        if (result.paymentId() != null) {
            var byId = paymentRepository.findById(result.paymentId());
            if (byId.isPresent()) {
                return byId.get();
            }
        }
        if (result.providerSessionId() != null) {
            return paymentRepository.findByProviderSessionId(result.providerSessionId()).orElse(null);
        }
        return null;
    }

    private void markSucceeded(PaymentEntity payment, WebhookResult result) {
        if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
            return;
        }
        payment.setStatus(PaymentStatus.SUCCEEDED);
        payment.setCompletedAt(Instant.now());
        if (result.providerPaymentId() != null) {
            payment.setProviderPaymentId(result.providerPaymentId());
        }
        paymentRepository.save(payment);

        UUID eventId = UUID.nameUUIDFromBytes(
                ("payment-succeeded:" + payment.getId()).getBytes(StandardCharsets.UTF_8));
        PaymentSucceededEvent event = new PaymentSucceededEvent(
                eventId,
                payment.getId(),
                payment.getUserId(),
                payment.getPlanCode(),
                payment.getAmountCents(),
                payment.getCurrency(),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                System.currentTimeMillis()
        );
        saveOutbox(payment, EventTypes.PAYMENT_SUCCEEDED, event);

        meterRegistry.counter("nexus_payments_total",
                "provider", payment.getProvider(),
                "status", "SUCCEEDED").increment();
        Counter.builder("nexus_payment_amount_cents_total")
                .tag("provider", payment.getProvider())
                .register(meterRegistry)
                .increment(payment.getAmountCents());
        log.info("Payment {} succeeded for user {} plan {}",
                payment.getId(), payment.getUserId(), payment.getPlanCode());
    }

    private void markFailed(PaymentEntity payment, String reason) {
        if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
            return;
        }
        payment.setStatus(PaymentStatus.FAILED);
        paymentRepository.save(payment);

        UUID eventId = UUID.nameUUIDFromBytes(
                ("payment-failed:" + payment.getId()).getBytes(StandardCharsets.UTF_8));
        PaymentFailedEvent event = new PaymentFailedEvent(
                eventId,
                payment.getId(),
                payment.getUserId(),
                payment.getPlanCode(),
                reason,
                System.currentTimeMillis()
        );
        saveOutbox(payment, EventTypes.PAYMENT_FAILED, event);
        meterRegistry.counter("nexus_payments_total",
                "provider", payment.getProvider(),
                "status", "FAILED").increment();
        log.warn("Payment {} failed: {}", payment.getId(), reason);
    }

    private void saveOutbox(PaymentEntity payment, String eventType, Object event) {
        outboxEventRepository.save(OutboxEventEntity.builder()
                .id(UUID.randomUUID())
                .aggregateType("payment")
                .aggregateId(payment.getId())
                .eventType(eventType)
                .payload(objectMapper.writeValueAsString(event))
                .status(OutboxStatus.NEW)
                .build());
    }

    private String planName(PaymentEntity payment) {
        if (payment.getMetadata() == null) {
            return payment.getPlanCode();
        }
        try {
            var node = objectMapper.readTree(payment.getMetadata());
            return node.path("planName").asString(payment.getPlanCode());
        } catch (Exception ex) {
            return payment.getPlanCode();
        }
    }
}
