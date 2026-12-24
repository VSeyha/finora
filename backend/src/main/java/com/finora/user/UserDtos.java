package com.finora.user;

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
            String profileImageUrl,
            String preferredLanguage,
            String timezone,
            String baseCurrencyCode,
            String dateFormat,
            String numberFormat,
            UserStatus status,
            Instant createdAt
    ) {
        public static UserProfileResponse from(User u) {
            return new UserProfileResponse(
                    u.getId(),
                    u.getFullName(),
                    u.getEmail(),
                    u.getRole(),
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
            String timezone
    ) {}
}
