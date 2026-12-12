package by.gendarme.billingservice.service;

import by.gendarme.billingservice.dto.BalanceResponse;
import by.gendarme.billingservice.dto.ReserveRequest;
import by.gendarme.billingservice.dto.ReserveResponse;
import by.gendarme.billingservice.dto.SettleRequest;
import by.gendarme.billingservice.dto.SettleResponse;
import by.gendarme.billingservice.dto.TokenTransactionResponse;
import by.gendarme.billingservice.dto.UsageDailyResponse;
import by.gendarme.billingservice.dto.UsageRecordResponse;
import by.gendarme.billingservice.dto.UsageSummaryResponse;
import by.gendarme.billingservice.entity.ReservationEntity;
import by.gendarme.billingservice.entity.TokenAccountEntity;
import by.gendarme.billingservice.entity.TokenTransactionEntity;
import by.gendarme.billingservice.entity.UsageRecordEntity;
import by.gendarme.billingservice.entity.enums.ReservationStatus;
import by.gendarme.billingservice.entity.enums.TransactionType;
import by.gendarme.billingservice.exception.InsufficientBalanceException;
import by.gendarme.billingservice.exception.NotFoundException;
import by.gendarme.billingservice.repository.ReservationRepository;
import by.gendarme.billingservice.repository.TokenAccountRepository;
import by.gendarme.billingservice.repository.TokenTransactionRepository;
import by.gendarme.billingservice.repository.UsageRecordRepository;
import by.gendarme.billingservice.repository.UsageTotals;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Slf4j
@Service
public class AccountService {

    private final TokenAccountRepository accountRepository;
    private final TokenTransactionRepository transactionRepository;
    private final ReservationRepository reservationRepository;
    private final UsageRecordRepository usageRepository;
    private final long reservationTtlSeconds;
    private final Counter tokensCharged;
    private final Counter tokensGranted;
    private final Counter reservationsCreated;

    public AccountService(TokenAccountRepository accountRepository,
                          TokenTransactionRepository transactionRepository,
                          ReservationRepository reservationRepository,
                          UsageRecordRepository usageRepository,
                          MeterRegistry meterRegistry,
                          @Value("${nexus.billing.reservation-ttl-seconds:900}") long reservationTtlSeconds) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.reservationRepository = reservationRepository;
        this.usageRepository = usageRepository;
        this.reservationTtlSeconds = reservationTtlSeconds;
        this.tokensCharged = Counter.builder("nexus_billing_tokens_charged_total")
                .description("Tokens charged across all users")
                .register(meterRegistry);
        this.tokensGranted = Counter.builder("nexus_billing_tokens_granted_total")
                .description("Tokens granted across all users")
                .register(meterRegistry);
        this.reservationsCreated = Counter.builder("nexus_billing_reservations_total")
                .description("Token reservations created")
                .register(meterRegistry);
    }

    @Transactional
    public TokenAccountEntity getOrCreate(UUID userId) {
        return accountRepository.findByUserId(userId)
                .orElseGet(() -> accountRepository.save(TokenAccountEntity.builder()
                        .id(UUID.randomUUID())
                        .userId(userId)
                        .build()));
    }

    /**
     * Idempotent credit. The reference id is the business idempotency key
     * (payment id, free-grant marker, renewal marker).
     */
    @Transactional
    public long credit(UUID userId, long amount, String reason, String referenceId, String metadata) {
        if (amount <= 0) {
            return 0;
        }
        if (transactionRepository.existsByReferenceId(referenceId)) {
            return 0;
        }

        getOrCreate(userId);
        TokenAccountEntity account = accountRepository.findForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("Token account not found: " + userId));

        account.setBalance(account.getBalance() + amount);
        account.setLifetimeGranted(account.getLifetimeGranted() + amount);
        accountRepository.save(account);

        transactionRepository.save(TokenTransactionEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .type(TransactionType.CREDIT)
                .amount(amount)
                .balanceAfter(account.getBalance())
                .reason(reason)
                .referenceId(referenceId)
                .metadata(metadata)
                .build());

        tokensGranted.increment(amount);
        return amount;
    }

    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        TokenAccountEntity account = getOrCreate(request.userId());

        if (request.free() || request.estimatedTokens() <= 0) {
            ReservationEntity reservation = reservationRepository.save(ReservationEntity.builder()
                    .id(UUID.randomUUID())
                    .requestId(request.requestId())
                    .userId(request.userId())
                    .model(request.model())
                    .reservedTokens(0)
                    .status(ReservationStatus.RESERVED)
                    .expiresAt(Instant.now().plusSeconds(reservationTtlSeconds))
                    .build());
            reservationsCreated.increment();
            return new ReserveResponse(reservation.getId(), 0, account.available(), true);
        }

        account = accountRepository.findForUpdate(request.userId())
                .orElseThrow(() -> new NotFoundException("Token account not found: " + request.userId()));

        long available = account.available();
        if (available < request.estimatedTokens()) {
            throw new InsufficientBalanceException(request.estimatedTokens(), available);
        }

        account.setReserved(account.getReserved() + request.estimatedTokens());
        accountRepository.save(account);

        ReservationEntity reservation = reservationRepository.save(ReservationEntity.builder()
                .id(UUID.randomUUID())
                .requestId(request.requestId())
                .userId(request.userId())
                .model(request.model())
                .reservedTokens(request.estimatedTokens())
                .status(ReservationStatus.RESERVED)
                .expiresAt(Instant.now().plusSeconds(reservationTtlSeconds))
                .build());

        reservationsCreated.increment();
        return new ReserveResponse(reservation.getId(), request.estimatedTokens(),
                account.available(), false);
    }

    @Transactional
    public SettleResponse settle(UUID requestId, SettleRequest request) {
        ReservationEntity reservation = reservationRepository.findForUpdateByRequestId(requestId)
                .orElseThrow(() -> new NotFoundException("Reservation not found: " + requestId));

        TokenAccountEntity account = accountRepository.findForUpdate(reservation.getUserId())
                .orElseThrow(() -> new NotFoundException("Token account not found: " + reservation.getUserId()));

        if (reservation.getStatus() == ReservationStatus.SETTLED) {
            return new SettleResponse(reservation.getChargedTokens(), account.getBalance(), account.available());
        }
        if (reservation.getStatus() != ReservationStatus.RESERVED) {
            return new SettleResponse(0, account.getBalance(), account.available());
        }

        long charge = Math.max(0, request.chargedTokens());
        account.setReserved(Math.max(0, account.getReserved() - reservation.getReservedTokens()));
        account.setBalance(account.getBalance() - charge);
        account.setLifetimeSpent(account.getLifetimeSpent() + charge);
        accountRepository.save(account);

        String chargeReference = "charge:" + requestId;
        if (charge > 0 && !transactionRepository.existsByReferenceId(chargeReference)) {
            transactionRepository.save(TokenTransactionEntity.builder()
                    .id(UUID.randomUUID())
                    .userId(reservation.getUserId())
                    .type(TransactionType.DEBIT)
                    .amount(-charge)
                    .balanceAfter(account.getBalance())
                    .reason("LLM_USAGE")
                    .referenceId(chargeReference)
                    .build());
        }

        long total = Math.max(0, request.promptTokens()) + Math.max(0, request.completionTokens());
        if (usageRepository.findByRequestId(requestId).isEmpty()) {
            usageRepository.save(UsageRecordEntity.builder()
                    .id(UUID.randomUUID())
                    .requestId(requestId)
                    .userId(reservation.getUserId())
                    .model(request.model() == null ? "unknown" : request.model())
                    .promptTokens(Math.max(0, request.promptTokens()))
                    .completionTokens(Math.max(0, request.completionTokens()))
                    .totalTokens(total)
                    .chargedTokens(charge)
                    .latencyMs(request.latencyMs())
                    .status(request.status())
                    .build());
        }

        reservation.setStatus(ReservationStatus.SETTLED);
        reservation.setChargedTokens(charge);
        reservation.setSettledAt(Instant.now());
        reservationRepository.save(reservation);

        if (charge > 0) {
            tokensCharged.increment(charge);
        }
        return new SettleResponse(charge, account.getBalance(), account.available());
    }

    @Transactional
    public void release(UUID requestId) {
        releaseInternal(requestId);
    }

    private void releaseInternal(UUID requestId) {
        reservationRepository.findForUpdateByRequestId(requestId).ifPresent(reservation -> {
            if (reservation.getStatus() != ReservationStatus.RESERVED) {
                return;
            }
            TokenAccountEntity account = accountRepository.findForUpdate(reservation.getUserId())
                    .orElse(null);
            if (account != null) {
                account.setReserved(Math.max(0, account.getReserved() - reservation.getReservedTokens()));
                accountRepository.save(account);
            }
            reservation.setStatus(ReservationStatus.RELEASED);
            reservation.setSettledAt(Instant.now());
            reservationRepository.save(reservation);
        });
    }

    @Transactional(readOnly = true)
    public boolean isReferenceApplied(String referenceId) {
        return transactionRepository.existsByReferenceId(referenceId);
    }

    @Transactional(readOnly = true)
    public BalanceResponse balance(UUID userId) {
        return accountRepository.findByUserId(userId)
                .map(BalanceResponse::from)
                .orElse(new BalanceResponse(userId, 0, 0, 0, 0, 0));
    }

    @Transactional(readOnly = true)
    public Page<TokenTransactionResponse> transactions(UUID userId, Pageable pageable) {
        return transactionRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(TokenTransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<UsageRecordResponse> usage(UUID userId, Pageable pageable) {
        return usageRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(UsageRecordResponse::from);
    }

    @Transactional(readOnly = true)
    public UsageSummaryResponse summary(UUID userId, Instant from, Instant to) {
        UsageTotals totals = usageRepository.totals(userId, from, to);
        if (totals == null) {
            return new UsageSummaryResponse(0, 0, 0, 0, from, to);
        }
        return UsageSummaryResponse.from(totals, from, to);
    }

    @Transactional(readOnly = true)
    public List<UsageDailyResponse> dailyUsage(UUID userId, Instant from, Instant to) {
        List<UsageRecordEntity> records = usageRepository
                .findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(userId, from, to);
        Map<LocalDate, long[]> buckets = new TreeMap<>();
        for (UsageRecordEntity record : records) {
            LocalDate day = record.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
            long[] bucket = buckets.computeIfAbsent(day, key -> new long[4]);
            bucket[0] += 1;
            bucket[1] += record.getPromptTokens();
            bucket[2] += record.getCompletionTokens();
            bucket[3] += record.getChargedTokens();
        }
        List<UsageDailyResponse> result = new ArrayList<>(buckets.size());
        buckets.forEach((day, bucket) -> result.add(new UsageDailyResponse(
                day, bucket[0], bucket[1], bucket[2], bucket[3])));
        return result;
    }

    @Scheduled(fixedDelayString = "${nexus.billing.reservation-cleanup-ms:60000}")
    @Transactional
    public void expireReservations() {
        List<ReservationEntity> expired = reservationRepository
                .findByStatusAndExpiresAtBefore(ReservationStatus.RESERVED, Instant.now());
        if (expired.isEmpty()) {
            return;
        }
        log.info("Releasing {} expired token reservation(s)", expired.size());
        for (ReservationEntity reservation : expired) {
            releaseInternal(reservation.getRequestId());
        }
    }

    @Transactional(readOnly = true)
    public Instant defaultFrom() {
        return Instant.now().minus(30, ChronoUnit.DAYS);
    }
}
