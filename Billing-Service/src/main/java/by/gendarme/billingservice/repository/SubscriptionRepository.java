package by.gendarme.billingservice.repository;

import by.gendarme.billingservice.entity.SubscriptionEntity;
import by.gendarme.billingservice.entity.enums.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, UUID> {

    Optional<SubscriptionEntity> findByUserId(UUID userId);

    List<SubscriptionEntity> findByStatusAndCurrentPeriodEndBefore(SubscriptionStatus status, Instant cutoff);

    long countByStatus(SubscriptionStatus status);
}
