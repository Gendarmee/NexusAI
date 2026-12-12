package by.gendarme.userservice.controller;

import by.gendarme.userservice.dto.UpdateProfileRequest;
import by.gendarme.userservice.dto.UserProfileResponse;
import by.gendarme.userservice.entity.UserProfileEntity;
import by.gendarme.userservice.security.CurrentUser;
import by.gendarme.userservice.security.UserContext;
import by.gendarme.userservice.service.UserProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Current user profile")
public class UserController {

    private final UserProfileService userProfileService;

    public UserController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get the current user profile", description = "Creates the local profile on first call.")
    public ResponseEntity<UserProfileResponse> me(@CurrentUser UserContext user) {
        UserProfileEntity profile = userProfileService.ensureProfile(user);
        return ResponseEntity.ok(UserProfileResponse.from(profile));
    }

    @PutMapping("/me")
    @Operation(summary = "Update the current user profile")
    public ResponseEntity<UserProfileResponse> update(@CurrentUser UserContext user,
                                                      @Valid @RequestBody UpdateProfileRequest request) {
        UserProfileEntity profile = userProfileService.updateProfile(user.userId(), request);
        return ResponseEntity.ok(UserProfileResponse.from(profile));
    }
}
