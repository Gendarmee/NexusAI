package by.gendarme.billingservice.service;

import by.gendarme.billingservice.dto.ReserveRequest;
import by.gendarme.billingservice.dto.ReserveResponse;
import by.gendarme.billingservice.dto.SettleRequest;
import by.gendarme.billingservice.dto.SettleResponse;
import by.gendarme.billingservice.entity.ReservationEntity;
import by.gendarme.billingservice.entity.TokenAccountEntity;
import by.gendarme.billingservice.entity.enums.ReservationStatus;
import by.gendarme.billingservice.entity.enums.UsageStatus;
import by.gendarme.billingservice.exception.InsufficientBalanceException;
import by.gendarme.billingservice.repository.ReservationRepository;
import by.gendarme.billingservice.repository.TokenAccountRepository;
import by.gendarme.billingservice.repository.TokenTransactionRepository;
import by.gendarme.billingservice.repository.UsageRecordRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private TokenAccountRepository accountRepository;
    @Mock
    private TokenTransactionRepository transactionRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private UsageRecordRepository usageRepository;

    private AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(accountRepository, transactionRepository,
                reservationRepository, usageRepository, new SimpleMeterRegistry(), 900);
    }

    @Test
    void reserveRejectsInsufficientBalance() {
        UUID userId = UUID.randomUUID();
        TokenAccountEntity account = account(userId, 100, 0);
        when(accountRepository.findByUserId(userId)).thenReturn(Optional.of(account));
        when(accountRepository.findForUpdate(userId)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.reserve(new ReserveRequest(
                UUID.randomUUID(), userId, 500, "nexus/chat", false)))
                .isInstanceOf(InsufficientBalanceException.class)
                .hasMessageContaining("required 500");
    }

    @Test
    void reserveCreatesZeroReservationForFreeModels() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        when(accountRepository.findByUserId(userId)).thenReturn(Optional.of(account(userId, 100, 0)));
        when(reservationRepository.save(any(ReservationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReserveResponse response = service.reserve(
                new ReserveRequest(requestId, userId, 500, "nexus/chat", true));

        assertThat(response.free()).isTrue();
        assertThat(response.reservedTokens()).isZero();
        assertThat(response.available()).isEqualTo(100);
    }

    @Test
    void settleChargesActualUsageAndReleasesReservation() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        TokenAccountEntity account = account(userId, 1000, 100);
        ReservationEntity reservation = ReservationEntity.builder()
                .id(UUID.randomUUID())
                .requestId(requestId)
                .userId(userId)
                .reservedTokens(100)
                .status(ReservationStatus.RESERVED)
                .expiresAt(Instant.now().plusSeconds(60))
                .build();

        when(reservationRepository.findForUpdateByRequestId(requestId)).thenReturn(Optional.of(reservation));
        when(accountRepository.findForUpdate(userId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(TokenAccountEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.existsByReferenceId(anyString())).thenReturn(false);
        when(usageRepository.findByRequestId(requestId)).thenReturn(Optional.empty());

        SettleResponse response = service.settle(requestId,
                new SettleRequest(10, 20, 30, "nexus/chat", 120L, UsageStatus.COMPLETED));

        assertThat(response.chargedTokens()).isEqualTo(30);
        assertThat(account.getBalance()).isEqualTo(970);
        assertThat(account.getReserved()).isZero();
        assertThat(account.getLifetimeSpent()).isEqualTo(30);
        verify(transactionRepository).save(any());
        verify(usageRepository).save(any());
    }

    @Test
    void settleIsIdempotent() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        TokenAccountEntity account = account(userId, 1000, 0);
        ReservationEntity reservation = ReservationEntity.builder()
                .id(UUID.randomUUID())
                .requestId(requestId)
                .userId(userId)
                .reservedTokens(100)
                .chargedTokens(30)
                .status(ReservationStatus.SETTLED)
                .expiresAt(Instant.now())
                .build();

        when(reservationRepository.findForUpdateByRequestId(requestId)).thenReturn(Optional.of(reservation));
        when(accountRepository.findForUpdate(userId)).thenReturn(Optional.of(account));

        SettleResponse response = service.settle(requestId,
                new SettleRequest(10, 20, 30, "nexus/chat", 120L, UsageStatus.COMPLETED));

        assertThat(response.chargedTokens()).isEqualTo(30);
        assertThat(account.getBalance()).isEqualTo(1000);
        verify(accountRepository, never()).save(any());
    }

    @Test
    void creditIsIdempotentByReference() {
        when(transactionRepository.existsByReferenceId("payment:123")).thenReturn(true);

        long credited = service.credit(UUID.randomUUID(), 5000,
                "PLAN_PURCHASE", "payment:123", null);

        assertThat(credited).isZero();
        verify(accountRepository, never()).save(any());
    }

    private TokenAccountEntity account(UUID userId, long balance, long reserved) {
        return TokenAccountEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .balance(balance)
                .reserved(reserved)
                .build();
    }
}

