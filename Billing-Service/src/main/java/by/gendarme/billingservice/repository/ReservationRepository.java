package by.gendarme.billingservice.repository;

import by.gendarme.billingservice.entity.ReservationEntity;
import by.gendarme.billingservice.entity.enums.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<ReservationEntity, UUID> {

    Optional<ReservationEntity> findByRequestId(UUID requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReservationEntity r where r.requestId = :requestId")
    Optional<ReservationEntity> findForUpdateByRequestId(@Param("requestId") UUID requestId);

    List<ReservationEntity> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant cutoff);

    long countByStatus(ReservationStatus status);
}
