package by.gendarme.billingservice.listener;

import by.gendarme.billingservice.entity.ProcessedEventEntity;
import by.gendarme.billingservice.repository.ProcessedEventRepository;
import by.gendarme.billingservice.service.SubscriptionService;
import by.gendarme.shared.events.EventTypes;
import by.gendarme.shared.events.PaymentFailedEvent;
import by.gendarme.shared.events.PaymentSucceededEvent;
import by.gendarme.shared.events.Topics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventConsumer {

    private final SubscriptionService subscriptionService;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = Topics.PAYMENT_SUCCEEDED, groupId = "billing-service")
    @Transactional
    public void onPaymentSucceeded(String payload) {
        PaymentSucceededEvent event;
        try {
            event = objectMapper.readValue(payload, PaymentSucceededEvent.class);
        } catch (Exception ex) {
            log.error("Cannot parse payment.succeeded payload, skipping: {}", ex.getMessage());
            return;
        }

        if (processedEventRepository.existsById(event.eventId())) {
            log.debug("payment.succeeded {} already processed", event.eventId());
            return;
        }

        subscriptionService.activatePaid(
                event.userId(),
                event.planCode(),
                event.provider(),
                event.providerPaymentId(),
                event.paymentId()
        );
        processedEventRepository.save(new ProcessedEventEntity(event.eventId(), EventTypes.PAYMENT_SUCCEEDED));
        log.info("Applied payment {} for user {} plan {}", event.paymentId(), event.userId(), event.planCode());
    }

    @KafkaListener(topics = Topics.PAYMENT_FAILED, groupId = "billing-service")
    @Transactional
    public void onPaymentFailed(String payload) {
        try {
            PaymentFailedEvent event = objectMapper.readValue(payload, PaymentFailedEvent.class);
            log.warn("Payment {} failed for user {}: {}", event.paymentId(), event.userId(), event.reason());
            if (!processedEventRepository.existsById(event.eventId())) {
                processedEventRepository.save(new ProcessedEventEntity(event.eventId(), EventTypes.PAYMENT_FAILED));
            }
        } catch (Exception ex) {
            log.error("Cannot parse payment.failed payload: {}", ex.getMessage());
        }
    }
}
