package by.gendarme.paymentservice.service;

import by.gendarme.paymentservice.entity.OutboxEventEntity;
import by.gendarme.paymentservice.entity.enums.OutboxStatus;
import by.gendarme.paymentservice.repository.OutboxEventRepository;
import by.gendarme.shared.events.EventTypes;
import by.gendarme.shared.events.Topics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelayString = "${nexus.payments.outbox-retry-ms:2000}")
    @Transactional
    public void publishPending() {
        List<OutboxEventEntity> events = outboxEventRepository
                .findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.NEW);
        for (OutboxEventEntity event : events) {
            String topic = topicFor(event.getEventType());
            if (topic == null) {
                event.setStatus(OutboxStatus.FAILED);
                outboxEventRepository.save(event);
                continue;
            }
            try {
                kafkaTemplate.send(topic, event.getAggregateId().toString(), event.getPayload())
                        .get(5, TimeUnit.SECONDS);
                event.setStatus(OutboxStatus.SENT);
                event.setSentAt(Instant.now());
                outboxEventRepository.save(event);
            } catch (Exception ex) {
                event.setAttempts(event.getAttempts() + 1);
                if (event.getAttempts() >= 20) {
                    event.setStatus(OutboxStatus.FAILED);
                    log.error("Outbox event {} failed permanently after {} attempts",
                            event.getId(), event.getAttempts());
                } else {
                    log.warn("Outbox event {} delivery failed (attempt {}): {}",
                            event.getId(), event.getAttempts(), ex.getMessage());
                }
                outboxEventRepository.save(event);
            }
        }
    }

    private String topicFor(String eventType) {
        return switch (eventType) {
            case EventTypes.PAYMENT_SUCCEEDED -> Topics.PAYMENT_SUCCEEDED;
            case EventTypes.PAYMENT_FAILED -> Topics.PAYMENT_FAILED;
            default -> null;
        };
    }
}
