package com.finora.admin;

import com.finora.auth.UserInvite;
import com.finora.user.User;
import com.finora.user.UserRole;
import com.finora.user.UserStatus;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AdminUserDtos {

    private AdminUserDtos() {}

    /**
     * Operational user summary for System Administrators (SRS §3.2).
     * Intentionally excludes all private financial records (accounts, balances, transactions).
     */
    public record AdminUserSummary(
            UUID id,
            String fullName,
            String email,
            UserRole role,
            UserStatus status,
            String requestNote,
            String baseCurrencyCode,
            String preferredLanguage,
            String timezone,
            Instant createdAt,
            Instant deactivatedAt
    ) {
        public static AdminUserSummary from(User u) {
            return new AdminUserSummary(
                    u.getId(),
                    u.getFullName(),
                    u.getEmail(),
                    u.getRole(),
                    u.getStatus(),
                    u.getRequestNote(),
                    u.getBaseCurrencyCode(),
                    u.getPreferredLanguage(),
                    u.getTimezone(),
                    u.getCreatedAt(),
                    u.getDeactivatedAt()
            );
        }
    }

    public record AdminUsersPageResponse(
            long totalUsers,
            long activeUsers,
            long pendingUsers,
            long deactivatedUsers,
            long adminUsers,
            List<AdminUserSummary> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record AdminCreateUserRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank(message = "Username is required")
            @Size(min = 2, max = 255, message = "Username must be between 2 and 255 characters")
            String email,
            @NotBlank @Size(min = 8, max = 128)
            @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                     message = "Password must contain uppercase, lowercase, and a digit")
            String password,
            @NotNull UserRole role,
            @Size(min = 3, max = 3) String baseCurrencyCode
    ) {}

    public record UpdateUserStatusRequest(@NotNull UserStatus status) {}

    public record UpdateUserRoleRequest(@NotNull UserRole role) {}

    public record CreateInviteRequest(
            @Size(max = 255, message = "Username must be at most 255 characters") String email,
            UserRole role,
            @Min(1) @Max(720) Integer expiresInHours,
            @Size(max = 255) String note
    ) {}

    public record InviteSummary(
            UUID id,
            String email,
            UserRole role,
            String note,
            String status,
            Instant expiresAt,
            Instant usedAt,
            Instant revokedAt,
            Instant createdAt
    ) {
        public static InviteSummary from(UserInvite inv) {
            return new InviteSummary(
                    inv.getId(),
                    inv.getEmail(),
                    inv.getRole(),
                    inv.getNote(),
                    inv.computeStatus(),
                    inv.getExpiresAt(),
                    inv.getUsedAt(),
                    inv.getRevokedAt(),
                    inv.getCreatedAt()
            );
        }
    }

    public record CreatedInviteResponse(
            String inviteToken,
            InviteSummary invite
    ) {}
}
