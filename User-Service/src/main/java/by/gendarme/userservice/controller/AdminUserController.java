package by.gendarme.userservice.controller;

import by.gendarme.shared.api.PageResponse;
import by.gendarme.userservice.dto.AdminUpdateRolesRequest;
import by.gendarme.userservice.dto.UserProfileResponse;
import by.gendarme.userservice.entity.UserProfileEntity;
import by.gendarme.userservice.security.AdminGuard;
import by.gendarme.userservice.security.CurrentUser;
import by.gendarme.userservice.security.UserContext;
import by.gendarme.userservice.service.UserProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "Admin: users", description = "User administration")
public class AdminUserController {

    private final UserProfileService userProfileService;

    public AdminUserController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping
    @Operation(summary = "List users")
    public ResponseEntity<PageResponse<UserProfileResponse>> list(
            @CurrentUser UserContext user,
            @RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AdminGuard.requireAdmin(user);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<UserProfileEntity> result = userProfileService.list(query,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(new PageResponse<>(
                result.getContent().stream().map(UserProfileResponse::from).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        ));
    }

    @PatchMapping("/{id}/roles")
    @Operation(summary = "Replace user roles")
    public ResponseEntity<UserProfileResponse> updateRoles(@CurrentUser UserContext user,
                                                           @PathVariable UUID id,
                                                           @Valid @RequestBody AdminUpdateRolesRequest request) {
        AdminGuard.requireAdmin(user);
        return ResponseEntity.ok(UserProfileResponse.from(
                userProfileService.updateRoles(id, request.roles())));
    }
}
