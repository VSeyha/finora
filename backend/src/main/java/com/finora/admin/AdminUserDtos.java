package com.finora.admin;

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
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 128)
            @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                     message = "Password must contain uppercase, lowercase, and a digit")
            String password,
            @NotNull UserRole role,
            @Size(min = 3, max = 3) String baseCurrencyCode
    ) {}

    public record UpdateUserStatusRequest(@NotNull UserStatus status) {}

    public record UpdateUserRoleRequest(@NotNull UserRole role) {}
}
