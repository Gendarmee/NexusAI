package by.gendarme.billingservice.controller;

import by.gendarme.billingservice.dto.BillingOverviewResponse;
import by.gendarme.billingservice.dto.SubscriptionResponse;
import by.gendarme.billingservice.dto.TokenTransactionResponse;
import by.gendarme.billingservice.dto.UsageDailyResponse;
import by.gendarme.billingservice.dto.UsageRecordResponse;
import by.gendarme.billingservice.security.CurrentUser;
import by.gendarme.billingservice.security.UserContext;
import by.gendarme.billingservice.service.AccountService;
import by.gendarme.billingservice.service.BillingService;
import by.gendarme.shared.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@RestController
@RequestMapping("/api/v1/billing")
@Tag(name = "Billing", description = "Current user balance, subscription and usage")
public class BillingController {

    private final BillingService billingService;
    private final AccountService accountService;

    public BillingController(BillingService billingService, AccountService accountService) {
        this.billingService = billingService;
        this.accountService = accountService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get balance, subscription, plan and 30-day usage")
    public ResponseEntity<BillingOverviewResponse> me(@CurrentUser UserContext user) {
        return ResponseEntity.ok(billingService.overview(user.userId()));
    }

    @GetMapping("/transactions")
    @Operation(summary = "Get token transaction history")
    public ResponseEntity<PageResponse<TokenTransactionResponse>> transactions(
            @CurrentUser UserContext user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<TokenTransactionResponse> result = accountService.transactions(
                user.userId(), PageRequest.of(Math.max(page, 0), clamp(size),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(toPage(result));
    }

    @GetMapping("/usage")
    @Operation(summary = "Get per-request usage history")
    public ResponseEntity<PageResponse<UsageRecordResponse>> usage(
            @CurrentUser UserContext user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<UsageRecordResponse> result = accountService.usage(
                user.userId(), PageRequest.of(Math.max(page, 0), clamp(size),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(toPage(result));
    }

    @GetMapping("/usage/daily")
    @Operation(summary = "Get daily usage aggregates")
    public ResponseEntity<List<UsageDailyResponse>> dailyUsage(
            @CurrentUser UserContext user,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        Instant end = to == null ? Instant.now() : to;
        Instant start = from == null ? end.minus(30, ChronoUnit.DAYS) : from;
        return ResponseEntity.ok(accountService.dailyUsage(user.userId(), start, end));
    }

    @PostMapping("/subscription/cancel")
    @Operation(summary = "Cancel auto-renewal at the end of the current period")
    public ResponseEntity<SubscriptionResponse> cancel(@CurrentUser UserContext user) {
        return ResponseEntity.ok(billingService.cancel(user.userId()));
    }

    @PostMapping("/subscription/resume")
    @Operation(summary = "Resume auto-renewal for the current subscription")
    public ResponseEntity<SubscriptionResponse> resume(@CurrentUser UserContext user) {
        return ResponseEntity.ok(billingService.resume(user.userId()));
    }

    private int clamp(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private <T> PageResponse<T> toPage(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
