package by.gendarme.billingservice.repository;

import by.gendarme.billingservice.entity.TokenTransactionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TokenTransactionRepository extends JpaRepository<TokenTransactionEntity, UUID> {

    Page<TokenTransactionEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    boolean existsByReferenceId(String referenceId);
}
