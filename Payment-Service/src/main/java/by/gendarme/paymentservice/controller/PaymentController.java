package by.gendarme.paymentservice.controller;

import by.gendarme.paymentservice.dto.CheckoutResponse;
import by.gendarme.paymentservice.dto.CreateCheckoutRequest;
import by.gendarme.paymentservice.dto.PaymentProvidersResponse;
import by.gendarme.paymentservice.dto.PaymentResponse;
import by.gendarme.paymentservice.security.CurrentUser;
import by.gendarme.paymentservice.security.UserContext;
import by.gendarme.paymentservice.service.PaymentService;
import by.gendarme.shared.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments", description = "Checkout, payment history and mock completion")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/providers")
    @Operation(summary = "Get enabled payment providers")
    public ResponseEntity<PaymentProvidersResponse> providers() {
        return ResponseEntity.ok(paymentService.providers());
    }

    @PostMapping("/checkout")
    @Operation(summary = "Create a checkout session for a plan")
    public ResponseEntity<CheckoutResponse> checkout(@CurrentUser UserContext user,
                                                     @Valid @RequestBody CreateCheckoutRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.createCheckout(user, request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user payment history")
    public ResponseEntity<PageResponse<PaymentResponse>> history(
            @CurrentUser UserContext user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<PaymentResponse> result = paymentService.history(user.userId(),
                PageRequest.of(Math.max(page, 0), clamp(size), Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(toPage(result));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a payment by id")
    public ResponseEntity<PaymentResponse> get(@CurrentUser UserContext user,
                                               @PathVariable UUID id) {
        return ResponseEntity.ok(paymentService.get(user.userId(), id));
    }

    @PostMapping("/mock/{id}/complete")
    @Operation(summary = "Complete a mock payment (local development only)")
    public ResponseEntity<PaymentResponse> completeMock(@CurrentUser UserContext user,
                                                        @PathVariable UUID id) {
        return ResponseEntity.ok(paymentService.completeMock(user, id));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an unpaid payment")
    public ResponseEntity<PaymentResponse> cancel(@CurrentUser UserContext user,
                                                  @PathVariable UUID id) {
        return ResponseEntity.ok(paymentService.cancel(user.userId(), id));
    }

    private int clamp(int size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private <T> PageResponse<T> toPage(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
