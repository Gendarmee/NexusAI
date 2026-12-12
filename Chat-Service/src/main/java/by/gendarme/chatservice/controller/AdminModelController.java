package by.gendarme.chatservice.controller;

import by.gendarme.chatservice.dto.AdminModelRequest;
import by.gendarme.chatservice.dto.ModelView;
import by.gendarme.chatservice.dto.SyncModelsResponse;
import by.gendarme.chatservice.security.AdminGuard;
import by.gendarme.chatservice.security.CurrentUser;
import by.gendarme.chatservice.security.UserContext;
import by.gendarme.chatservice.service.ModelCatalogService;
import by.gendarme.chatservice.service.OpenRouterSyncService;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/admin/models")
@Tag(name = "Admin: models", description = "Model catalog administration")
public class AdminModelController {

    private final ModelCatalogService modelCatalogService;
    private final OpenRouterSyncService openRouterSyncService;

    public AdminModelController(ModelCatalogService modelCatalogService,
                                OpenRouterSyncService openRouterSyncService) {
        this.modelCatalogService = modelCatalogService;
        this.openRouterSyncService = openRouterSyncService;
    }

    @GetMapping
    @Operation(summary = "List all models, including disabled")
    public Flux<ModelView> list(@CurrentUser UserContext user) {
        AdminGuard.requireAdmin(user);
        return modelCatalogService.listAll();
    }

    @PostMapping
    @Operation(summary = "Create a model")
    public Mono<ResponseEntity<ModelView>> create(@CurrentUser UserContext user,
                                                  @Valid @RequestBody AdminModelRequest request) {
        AdminGuard.requireAdmin(user);
        return modelCatalogService.create(request)
                .map(model -> ResponseEntity.status(HttpStatus.CREATED).body(ModelView.from(model)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a model")
    public Mono<ModelView> update(@CurrentUser UserContext user,
                                  @PathVariable String id,
                                  @Valid @RequestBody AdminModelRequest request) {
        AdminGuard.requireAdmin(user);
        return modelCatalogService.update(id, request).map(ModelView::from);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a model")
    public Mono<ResponseEntity<Void>> delete(@CurrentUser UserContext user,
                                             @PathVariable String id) {
        AdminGuard.requireAdmin(user);
        return modelCatalogService.delete(id)
                .thenReturn(ResponseEntity.noContent().build());
    }

    @PostMapping("/sync")
    @Operation(summary = "Import models from OpenRouter")
    public Mono<SyncModelsResponse> sync(@CurrentUser UserContext user) {
        AdminGuard.requireAdmin(user);
        return openRouterSyncService.sync();
    }
}
