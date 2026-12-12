package by.gendarme.billingservice.repository;

import by.gendarme.billingservice.entity.UsageRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsageRecordRepository extends JpaRepository<UsageRecordEntity, UUID> {

    Optional<UsageRecordEntity> findByRequestId(UUID requestId);

    Page<UsageRecordEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    List<UsageRecordEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
            UUID userId, Instant from, Instant to);

    @Query("""
            select count(u) as requests,
                   coalesce(sum(u.promptTokens), 0) as promptTokens,
                   coalesce(sum(u.completionTokens), 0) as completionTokens,
                   coalesce(sum(u.chargedTokens), 0) as chargedTokens
            from UsageRecordEntity u
            where u.userId = :userId and u.createdAt >= :from and u.createdAt < :to
            """)
    UsageTotals totals(@Param("userId") UUID userId,
                       @Param("from") Instant from,
                       @Param("to") Instant to);
}
