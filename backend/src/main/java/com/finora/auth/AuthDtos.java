package com.finora.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
            String fullName,

            @NotBlank(message = "Username is required")
            @Size(min = 2, max = 255, message = "Username must be between 2 and 255 characters")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 128, message = "Password must be at least 8 characters")
            @Pattern(
                    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                    message = "Password must contain at least one uppercase letter, one lowercase letter, and one digit"
            )
            String password,

            @NotBlank(message = "Password confirmation is required")
            String passwordConfirmation,

            @Size(min = 3, max = 3, message = "Base currency must be a 3-letter ISO 4217 code")
            String baseCurrencyCode,

            @Size(max = 128)
            String inviteToken,

            @Size(max = 300, message = "Request note must be at most 300 characters")
            String requestNote
    ) {}

    public record RegisterResponse(
            String status,
            String message,
            AuthResponse auth
    ) {}

    public record InviteValidationResponse(
            boolean valid,
            String email,
            String role,
            Instant expiresAt,
            String message
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Username is required")
            @Size(max = 255, message = "Username must be at most 255 characters")
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record ForgotPasswordRequest(
            @NotBlank(message = "Username is required")
            @Size(max = 255, message = "Username must be at most 255 characters")
            String email
    ) {}

    public record ResetPasswordRequest(
            @NotBlank(message = "Reset token is required")
            String token,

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

    public record ResetTokenValidationResponse(
            boolean valid,
            Instant expiresAt,
            String message
    ) {}

    public record AuthUserSummary(
            UUID id,
            String fullName,
            String email,
            String role,
            String baseCurrencyCode,
            String timezone,
            String preferredLanguage
    ) {}

    public record AuthResponse(
            String accessToken,
            long expiresInSeconds,
            AuthUserSummary user
    ) {}
}
