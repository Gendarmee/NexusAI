package by.gendarme.billingservice.controller;

import by.gendarme.billingservice.dto.PlanResponse;
import by.gendarme.billingservice.service.PlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/plans")
@Tag(name = "Plans", description = "Public plan catalog")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    @Operation(summary = "List active plans")
    public ResponseEntity<List<PlanResponse>> list() {
        return ResponseEntity.ok(planService.listActive().stream()
                .map(PlanResponse::from)
                .toList());
    }

    @GetMapping("/{code}")
    @Operation(summary = "Get a plan by code")
    public ResponseEntity<PlanResponse> get(@PathVariable String code) {
        return ResponseEntity.ok(PlanResponse.from(planService.getRequired(code)));
    }
}
