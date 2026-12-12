package by.gendarme.billingservice.controller;

import by.gendarme.billingservice.dto.CreatePlanRequest;
import by.gendarme.billingservice.dto.PlanResponse;
import by.gendarme.billingservice.security.AdminGuard;
import by.gendarme.billingservice.security.CurrentUser;
import by.gendarme.billingservice.security.UserContext;
import by.gendarme.billingservice.service.PlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/plans")
@Tag(name = "Admin: plans", description = "Plan catalog administration")
public class AdminPlanController {

    private final PlanService planService;

    public AdminPlanController(PlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    @Operation(summary = "List all plans, including inactive")
    public ResponseEntity<List<PlanResponse>> list(@CurrentUser UserContext user) {
        AdminGuard.requireAdmin(user);
        return ResponseEntity.ok(planService.listAll().stream()
                .map(PlanResponse::from)
                .toList());
    }

    @PostMapping
    @Operation(summary = "Create a plan")
    public ResponseEntity<PlanResponse> create(@CurrentUser UserContext user,
                                               @Valid @RequestBody CreatePlanRequest request) {
        AdminGuard.requireAdmin(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(PlanResponse.from(planService.create(request)));
    }

    @PutMapping("/{code}")
    @Operation(summary = "Update a plan")
    public ResponseEntity<PlanResponse> update(@CurrentUser UserContext user,
                                               @PathVariable String code,
                                               @Valid @RequestBody CreatePlanRequest request) {
        AdminGuard.requireAdmin(user);
        return ResponseEntity.ok(PlanResponse.from(planService.update(code, request)));
    }

    @DeleteMapping("/{code}")
    @Operation(summary = "Deactivate a plan")
    public ResponseEntity<Void> deactivate(@CurrentUser UserContext user,
                                           @PathVariable String code) {
        AdminGuard.requireAdmin(user);
        planService.deactivate(code);
        return ResponseEntity.noContent().build();
    }
}
