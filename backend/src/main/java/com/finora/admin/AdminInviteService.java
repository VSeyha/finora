package com.finora.admin;

import com.finora.auth.AuthService;
import com.finora.auth.UserInvite;
import com.finora.auth.UserInviteRepository;
import com.finora.common.audit.AuditService;
import com.finora.common.error.FinoraException;
import com.finora.user.UserRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminInviteService {

    private final UserInviteRepository userInviteRepository;
    private final AuditService auditService;

    public AdminInviteService(UserInviteRepository userInviteRepository, AuditService auditService) {
        this.userInviteRepository = userInviteRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<AdminUserDtos.InviteSummary> listInvites() {
        return userInviteRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(AdminUserDtos.InviteSummary::from)
                .toList();
    }

    @Transactional
    public AdminUserDtos.CreatedInviteResponse createInvite(UUID adminId, AdminUserDtos.CreateInviteRequest request) {
        String rawToken = AuthService.generateOpaqueToken();
        int hours = (request.expiresInHours() != null && request.expiresInHours() > 0)
                ? Math.min(request.expiresInHours(), 720)
                : 48;

        UserInvite invite = new UserInvite();
        invite.setTokenHash(AuthService.sha256Hex(rawToken));
        if (request.email() != null && !request.email().isBlank()) {
            String normalized = request.email().trim().toLowerCase();
            if (normalized.length() < 2 || normalized.length() > 255) {
                throw FinoraException.badRequest("invalid-username", "Username must be between 2 and 255 characters.");
            }
            invite.setEmail(normalized);
        }
        invite.setRole(request.role() != null ? request.role() : UserRole.USER);
        if (request.note() != null && !request.note().isBlank()) {
            invite.setNote(request.note().trim());
        }
        invite.setCreatedBy(adminId);
        invite.setExpiresAt(Instant.now().plus(Duration.ofHours(hours)));

        invite = userInviteRepository.save(invite);

        auditService.record(adminId, "USER_INVITE", invite.getId(), "ADMIN_CREATE_INVITE", null, Map.of(
                "role", invite.getRole().name(),
                "emailRestricted", invite.getEmail() != null ? invite.getEmail() : "ANY",
                "expiresAt", invite.getExpiresAt().toString()
        ));

        return new AdminUserDtos.CreatedInviteResponse(rawToken, AdminUserDtos.InviteSummary.from(invite));
    }

    @Transactional
    public AdminUserDtos.InviteSummary revokeInvite(UUID adminId, UUID inviteId) {
        UserInvite invite = userInviteRepository.findById(inviteId)
                .orElseThrow(() -> FinoraException.notFound("invite-not-found", "Invite link not found."));

        if (invite.getUsedAt() != null) {
            throw FinoraException.conflict("invite-already-used", "This invite link has already been used.");
        }
        if (invite.getRevokedAt() == null) {
            invite.setRevokedAt(Instant.now());
            invite = userInviteRepository.save(invite);
            auditService.record(adminId, "USER_INVITE", inviteId, "ADMIN_REVOKE_INVITE", null, Map.of(
                    "revokedAt", invite.getRevokedAt().toString()
            ));
        }
        return AdminUserDtos.InviteSummary.from(invite);
    }
}
