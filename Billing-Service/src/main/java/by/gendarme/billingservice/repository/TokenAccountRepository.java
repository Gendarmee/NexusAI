package by.gendarme.billingservice.repository;

import by.gendarme.billingservice.entity.TokenAccountEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TokenAccountRepository extends JpaRepository<TokenAccountEntity, UUID> {

    Optional<TokenAccountEntity> findByUserId(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from TokenAccountEntity a where a.userId = :userId")
    Optional<TokenAccountEntity> findForUpdate(@Param("userId") UUID userId);

    @Query("select coalesce(sum(a.balance), 0) from TokenAccountEntity a")
    long sumBalance();

    @Query("select coalesce(sum(a.balance - a.reserved), 0) from TokenAccountEntity a")
    long sumAvailable();

    @Query("select coalesce(sum(a.lifetimeSpent), 0) from TokenAccountEntity a")
    long sumLifetimeSpent();
}
