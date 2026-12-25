package com.finora.admin;

import com.finora.common.security.AuthenticatedUser;
import com.finora.user.UserRole;
import com.finora.user.UserStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public AdminUserDtos.AdminUsersPageResponse listUsers(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) UserRole role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return adminUserService.listUsers(q, status, role, page, size);
    }

    @PostMapping
    public ResponseEntity<AdminUserDtos.AdminUserSummary> createUser(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody AdminUserDtos.AdminCreateUserRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminUserService.createUser(admin.id(), request));
    }

    @PostMapping("/{id}/approve")
    public AdminUserDtos.AdminUserSummary approveUser(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID id
    ) {
        return adminUserService.approveUser(admin.id(), id);
    }

    @PostMapping("/{id}/reject")
    public AdminUserDtos.AdminUserSummary rejectUser(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID id
    ) {
        return adminUserService.rejectUser(admin.id(), id);
    }

    @PatchMapping("/{id}/status")
    public AdminUserDtos.AdminUserSummary updateStatus(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID id,
            @Valid @RequestBody AdminUserDtos.UpdateUserStatusRequest request
    ) {
        return adminUserService.updateStatus(admin.id(), id, request.status());
    }

    @PatchMapping("/{id}/role")
    public AdminUserDtos.AdminUserSummary updateRole(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID id,
            @Valid @RequestBody AdminUserDtos.UpdateUserRoleRequest request
    ) {
        return adminUserService.updateRole(admin.id(), id, request.role());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID id
    ) {
        adminUserService.deleteUser(admin.id(), id);
        return ResponseEntity.noContent().build();
    }
}
