package by.gendarme.billingservice.listener;

import by.gendarme.billingservice.entity.ProcessedEventEntity;
import by.gendarme.billingservice.repository.ProcessedEventRepository;
import by.gendarme.billingservice.service.SubscriptionService;
import by.gendarme.shared.events.EventTypes;
import by.gendarme.shared.events.Topics;
import by.gendarme.shared.events.UserCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserCreatedConsumer {

    private final SubscriptionService subscriptionService;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = Topics.USER_CREATED, groupId = "billing-service")
    @Transactional
    public void onUserCreated(String payload) {
        UserCreatedEvent event;
        try {
            event = objectMapper.readValue(payload, UserCreatedEvent.class);
        } catch (Exception ex) {
            log.error("Cannot parse user.created payload: {}", ex.getMessage());
            return;
        }

        if (processedEventRepository.existsById(event.eventId())) {
            return;
        }

        subscriptionService.ensureFree(event.userId());
        processedEventRepository.save(new ProcessedEventEntity(event.eventId(), EventTypes.USER_CREATED));
        log.info("Provisioned free plan for user {}", event.userId());
    }
}
