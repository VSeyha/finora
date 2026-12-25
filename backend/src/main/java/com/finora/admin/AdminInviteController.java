package com.finora.admin;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/invites")
public class AdminInviteController {

    private final AdminInviteService adminInviteService;

    public AdminInviteController(AdminInviteService adminInviteService) {
        this.adminInviteService = adminInviteService;
    }

    @GetMapping
    public List<AdminUserDtos.InviteSummary> listInvites() {
        return adminInviteService.listInvites();
    }

    @PostMapping
    public ResponseEntity<AdminUserDtos.CreatedInviteResponse> createInvite(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody AdminUserDtos.CreateInviteRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminInviteService.createInvite(admin.id(), request));
    }

    @PostMapping("/{id}/revoke")
    public AdminUserDtos.InviteSummary revokeInvite(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID id
    ) {
        return adminInviteService.revokeInvite(admin.id(), id);
    }
}
