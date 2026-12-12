package by.gendarme.paymentservice.controller;

import by.gendarme.paymentservice.dto.PaymentResponse;
import by.gendarme.paymentservice.security.AdminGuard;
import by.gendarme.paymentservice.security.CurrentUser;
import by.gendarme.paymentservice.security.UserContext;
import by.gendarme.paymentservice.service.PaymentService;
import by.gendarme.shared.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/payments")
@Tag(name = "Admin: payments", description = "Payment administration")
public class AdminPaymentController {

    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping
    @Operation(summary = "List all payments")
    public ResponseEntity<PageResponse<PaymentResponse>> list(
            @CurrentUser UserContext user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AdminGuard.requireAdmin(user);
        Page<PaymentResponse> result = paymentService.adminHistory(
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(new PageResponse<>(result.getContent(), result.getNumber(),
                result.getSize(), result.getTotalElements(), result.getTotalPages()));
    }
}
