package by.gendarme.paymentservice.repository;

import by.gendarme.paymentservice.entity.PaymentEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PaymentEventRepository extends JpaRepository<PaymentEventEntity, UUID> {

    boolean existsByEventId(String eventId);
}
