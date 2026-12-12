package by.gendarme.billingservice.controller;

import by.gendarme.billingservice.dto.BalanceResponse;
import by.gendarme.billingservice.dto.ReserveRequest;
import by.gendarme.billingservice.dto.ReserveResponse;
import by.gendarme.billingservice.dto.SettleRequest;
import by.gendarme.billingservice.dto.SettleResponse;
import by.gendarme.billingservice.dto.SubscriptionResponse;
import by.gendarme.billingservice.service.AccountService;
import by.gendarme.billingservice.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Hidden
@RestController
@RequestMapping("/internal/billing")
public class InternalBillingController {

    private final AccountService accountService;
    private final SubscriptionService subscriptionService;

    public InternalBillingController(AccountService accountService,
                                     SubscriptionService subscriptionService) {
        this.accountService = accountService;
        this.subscriptionService = subscriptionService;
    }

    @PostMapping("/reservations")
    public ResponseEntity<ReserveResponse> reserve(@Valid @RequestBody ReserveRequest request) {
        return ResponseEntity.ok(accountService.reserve(request));
    }

    @PostMapping("/reservations/{requestId}/settle")
    public ResponseEntity<SettleResponse> settle(@PathVariable UUID requestId,
                                                 @Valid @RequestBody SettleRequest request) {
        return ResponseEntity.ok(accountService.settle(requestId, request));
    }

    @PostMapping("/reservations/{requestId}/release")
    public ResponseEntity<Void> release(@PathVariable UUID requestId) {
        accountService.release(requestId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/balance/{userId}")
    public ResponseEntity<BalanceResponse> balance(@PathVariable UUID userId) {
        return ResponseEntity.ok(accountService.balance(userId));
    }

    @GetMapping("/subscriptions/{userId}")
    public ResponseEntity<SubscriptionResponse> subscription(@PathVariable UUID userId) {
        return ResponseEntity.ok(SubscriptionResponse.from(subscriptionService.ensureFree(userId)));
    }

    /**
     * Test/admin hook: run the renewal decision for one user immediately.
     * The regular scheduler uses the same code path.
     */
    @PostMapping("/subscriptions/{userId}/renew")
    public ResponseEntity<SubscriptionResponse> renew(@PathVariable UUID userId) {
        return ResponseEntity.ok(SubscriptionResponse.from(subscriptionService.refresh(userId)));
    }
}
