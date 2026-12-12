package by.gendarme.userservice.controller;

import by.gendarme.userservice.dto.ApiKeyValidationRequest;
import by.gendarme.userservice.dto.ApiKeyValidationResponse;
import by.gendarme.userservice.dto.UserProfileResponse;
import by.gendarme.userservice.service.ApiKeyService;
import by.gendarme.userservice.service.UserProfileService;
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
@RequestMapping("/internal")
public class InternalUserController {

    private final UserProfileService userProfileService;
    private final ApiKeyService apiKeyService;

    public InternalUserController(UserProfileService userProfileService, ApiKeyService apiKeyService) {
        this.userProfileService = userProfileService;
        this.apiKeyService = apiKeyService;
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<UserProfileResponse> getUser(@PathVariable UUID id) {
        return ResponseEntity.ok(UserProfileResponse.from(userProfileService.getRequired(id)));
    }

    @PostMapping("/api-keys/validate")
    public ResponseEntity<ApiKeyValidationResponse> validateApiKey(
            @Valid @RequestBody ApiKeyValidationRequest request) {
        return ResponseEntity.ok(apiKeyService.validate(request.key()));
    }
}
