package by.gendarme.userservice.controller;

import by.gendarme.userservice.dto.ApiKeyResponse;
import by.gendarme.userservice.dto.CreateApiKeyRequest;
import by.gendarme.userservice.dto.CreatedApiKeyResponse;
import by.gendarme.userservice.security.CurrentUser;
import by.gendarme.userservice.security.UserContext;
import by.gendarme.userservice.service.ApiKeyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users/me/api-keys")
@Tag(name = "API Keys", description = "OpenAI-compatible API keys")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;

    public ApiKeyController(ApiKeyService apiKeyService) {
        this.apiKeyService = apiKeyService;
    }

    @GetMapping
    @Operation(summary = "List API keys (the secret value is never returned)")
    public ResponseEntity<List<ApiKeyResponse>> list(@CurrentUser UserContext user) {
        return ResponseEntity.ok(apiKeyService.list(user.userId()));
    }

    @PostMapping
    @Operation(summary = "Create an API key", description = "The full key is returned only once.")
    public ResponseEntity<CreatedApiKeyResponse> create(@CurrentUser UserContext user,
                                                        @Valid @RequestBody CreateApiKeyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(apiKeyService.create(user.userId(), request.name()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Revoke an API key")
    public ResponseEntity<Void> revoke(@CurrentUser UserContext user,
                                       @PathVariable UUID id) {
        apiKeyService.revoke(user.userId(), id);
        return ResponseEntity.noContent().build();
    }
}
