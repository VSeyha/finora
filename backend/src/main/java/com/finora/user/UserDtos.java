package com.finora.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class UserDtos {

    private UserDtos() {}

    public record UserProfileResponse(
            UUID id,
            String fullName,
            String email,
            UserRole role,
            boolean defaultAdmin,
            String profileImageUrl,
            String preferredLanguage,
            String timezone,
            String baseCurrencyCode,
            String dateFormat,
            String numberFormat,
            UserStatus status,
            Instant createdAt
    ) {
        public static UserProfileResponse from(User u, boolean defaultAdmin) {
            return new UserProfileResponse(
                    u.getId(),
                    u.getFullName(),
                    u.getEmail(),
                    u.getRole(),
                    defaultAdmin,
                    u.getProfileImageUrl(),
                    u.getPreferredLanguage(),
                    u.getTimezone(),
                    u.getBaseCurrencyCode(),
                    u.getDateFormat(),
                    u.getNumberFormat(),
                    u.getStatus(),
                    u.getCreatedAt()
            );
        }
    }

    public record UpdateProfileRequest(
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
            String fullName,

            @Email(message = "Email must be valid")
            @Size(max = 255)
            String email,

            @Size(max = 512)
            String profileImageUrl,

            @Size(min = 2, max = 10)
            String preferredLanguage,

            @Size(min = 2, max = 64)
            String timezone
    ) {}

    public record UpdatePreferencesRequest(
            @Size(min = 3, max = 3, message = "Base currency must be a 3-letter ISO 4217 code")
            String baseCurrencyCode,

            @Size(min = 4, max = 20)
            String dateFormat,

            @Size(min = 4, max = 20)
            String numberFormat,

            @Size(min = 2, max = 64)
            String timezone,

            @Size(min = 2, max = 10)
            String preferredLanguage
    ) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required")
            String currentPassword,

            @NotBlank(message = "New password is required")
            @Size(min = 8, max = 128, message = "Password must be at least 8 characters")
            @Pattern(
                    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                    message = "Password must contain at least one uppercase letter, one lowercase letter, and one digit"
            )
            String newPassword,

            @NotBlank(message = "Password confirmation is required")
            String passwordConfirmation
    ) {}
}
