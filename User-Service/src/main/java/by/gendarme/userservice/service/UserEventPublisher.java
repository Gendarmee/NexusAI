package by.gendarme.userservice.service;

import by.gendarme.shared.events.Topics;
import by.gendarme.shared.events.UserCreatedEvent;
import by.gendarme.userservice.entity.UserProfileEntity;
import by.gendarme.userservice.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final UserProfileRepository userProfileRepository;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public void publish(UUID userId) {
        userProfileRepository.findById(userId)
                .filter(profile -> !profile.isProvisioned())
                .ifPresent(this::send);
    }

    @Transactional
    public void send(UserProfileEntity profile) {
        // Deterministic event id: duplicate deliveries are harmless because
        // Billing treats "user already provisioned" as a no-op.
        UserCreatedEvent event = new UserCreatedEvent(
                profile.getId(),
                profile.getId(),
                profile.getEmail(),
                profile.getDisplayName(),
                System.currentTimeMillis()
        );
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(Topics.USER_CREATED, profile.getId().toString(), payload)
                    .whenComplete((result, error) -> {
                        if (error == null) {
                            transactionTemplate.executeWithoutResult(status ->
                                    userProfileRepository.markProvisioned(profile.getId()));
                        } else {
                            log.warn("Failed to publish user.created for {}, will retry: {}",
                                    profile.getId(), error.getMessage());
                        }
                    });
        } catch (Exception ex) {
            log.warn("Failed to serialize user.created for {}", profile.getId(), ex);
        }
    }

    @Scheduled(fixedDelayString = "${nexus.user-provisioning.retry-ms:15000}")
    @Transactional(readOnly = true)
    public void retryPending() {
        var pending = userProfileRepository.findTop50ByProvisionedFalseOrderByCreatedAtAsc();
        if (!pending.isEmpty()) {
            log.info("Retrying user.created publication for {} profile(s)", pending.size());
            pending.forEach(this::send);
        }
    }
}
