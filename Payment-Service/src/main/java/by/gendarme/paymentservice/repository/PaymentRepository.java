package by.gendarme.paymentservice.repository;

import by.gendarme.paymentservice.entity.PaymentEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<PaymentEntity, UUID> {

    Page<PaymentEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Optional<PaymentEntity> findByIdAndUserId(UUID id, UUID userId);

    Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentEntity> findByProviderSessionId(String providerSessionId);

    Optional<PaymentEntity> findByProviderPaymentId(String providerPaymentId);

    Page<PaymentEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
