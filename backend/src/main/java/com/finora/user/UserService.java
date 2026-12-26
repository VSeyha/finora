package com.finora.user;

import com.finora.auth.RefreshTokenRepository;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final CurrencyRepository currencyRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final String defaultAdminEmail;

    public UserService(
            UserRepository userRepository,
            CurrencyRepository currencyRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            @Value("${finora.admin.email:admin@finora.app}") String defaultAdminEmail
    ) {
        this.userRepository = userRepository;
        this.currencyRepository = currencyRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.defaultAdminEmail = defaultAdminEmail != null ? defaultAdminEmail.trim().toLowerCase() : "";
    }

    public boolean isDefaultAdmin(User user) {
        if (user == null || user.getEmail() == null || defaultAdminEmail.isBlank()) {
            return false;
        }
        return user.getEmail().trim().equalsIgnoreCase(defaultAdminEmail);
    }

    @Transactional(readOnly = true)
    public UserDtos.UserProfileResponse getProfile(UUID userId) {
        User user = findActiveUser(userId);
        return UserDtos.UserProfileResponse.from(user, isDefaultAdmin(user));
    }

    @Transactional
    public UserDtos.UserProfileResponse updateProfile(UUID userId, UserDtos.UpdateProfileRequest request) {
        User user = findActiveUser(userId);
        if (isDefaultAdmin(user)) {
            throw FinoraException.forbidden(
                    "default-admin-profile-locked",
                    "The default Finora Admin profile is protected and cannot be updated."
            );
        }

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.email() != null && !request.email().isBlank()) {
            String normalizedEmail = request.email().trim().toLowerCase();
            if (normalizedEmail.length() < 2 || normalizedEmail.length() > 255) {
                throw FinoraException.badRequest(
                        "invalid-username",
                        "Username must be between 2 and 255 characters."
                );
            }
            if (!normalizedEmail.equalsIgnoreCase(user.getEmail())) {
                if (normalizedEmail.equalsIgnoreCase(defaultAdminEmail)
                        || userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                    throw FinoraException.conflict(
                            "email-already-exists",
                            "An account with this username already exists."
                    );
                }
                user.setEmail(normalizedEmail);
            }
        }
        if (request.profileImageUrl() != null) {
            String trimmed = request.profileImageUrl().trim();
            if (trimmed.isEmpty()) {
                user.setProfileImageUrl(null);
            } else {
                if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
                    throw FinoraException.badRequest(
                            "invalid-profile-image-url",
                            "Profile image URL must start with http:// or https://"
                    );
                }
                user.setProfileImageUrl(trimmed);
            }
        }
        if (request.preferredLanguage() != null && !request.preferredLanguage().isBlank()) {
            user.setPreferredLanguage(request.preferredLanguage().trim());
        }
        if (request.timezone() != null && !request.timezone().isBlank()) {
            validateTimezone(request.timezone().trim());
            user.setTimezone(request.timezone().trim());
        }
        User saved = userRepository.save(user);
        return UserDtos.UserProfileResponse.from(saved, isDefaultAdmin(saved));
    }

    @Transactional
    public UserDtos.UserProfileResponse updatePreferences(UUID userId, UserDtos.UpdatePreferencesRequest request) {
        User user = findActiveUser(userId);
        if (request.baseCurrencyCode() != null && !request.baseCurrencyCode().isBlank()) {
            String code = request.baseCurrencyCode().trim().toUpperCase();
            if (!currencyRepository.existsByCodeAndActiveTrue(code)) {
                throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + code);
            }
            // FR-02-004: Changing base currency never mutates historical transactions
            user.setBaseCurrencyCode(code);
        }
        if (request.dateFormat() != null && !request.dateFormat().isBlank()) {
            user.setDateFormat(request.dateFormat().trim());
        }
        if (request.numberFormat() != null && !request.numberFormat().isBlank()) {
            user.setNumberFormat(request.numberFormat().trim());
        }
        if (request.timezone() != null && !request.timezone().isBlank()) {
            validateTimezone(request.timezone().trim());
            user.setTimezone(request.timezone().trim());
        }
        if (request.preferredLanguage() != null && !request.preferredLanguage().isBlank()) {
            user.setPreferredLanguage(request.preferredLanguage().trim());
        }
        User saved = userRepository.save(user);
        return UserDtos.UserProfileResponse.from(saved, isDefaultAdmin(saved));
    }

    @Transactional
    public void changePassword(UUID userId, UserDtos.ChangePasswordRequest request) {
        User user = findActiveUser(userId);
        if (isDefaultAdmin(user)) {
            throw FinoraException.forbidden(
                    "default-admin-profile-locked",
                    "The default Finora Admin password is protected and cannot be changed from profile settings."
            );
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw FinoraException.badRequest("invalid-current-password", "Current password is incorrect.");
        }
        if (!request.newPassword().equals(request.passwordConfirmation())) {
            throw FinoraException.badRequest("password-mismatch", "New password and confirmation do not match.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    @Transactional
    public void deactivateAccount(UUID userId) {
        User user = findActiveUser(userId);
        if (isDefaultAdmin(user)) {
            throw FinoraException.forbidden(
                    "default-admin-protected",
                    "The default Finora Admin account cannot be deactivated."
            );
        }
        user.setStatus(UserStatus.DEACTIVATED);
        user.setDeactivatedAt(Instant.now());
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(userId, Instant.now());
    }

    private User findActiveUser(UUID userId) {
        return userRepository.findById(userId)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
    }

    private void validateTimezone(String tz) {
        try {
            ZoneId.of(tz);
        } catch (Exception ex) {
            throw FinoraException.badRequest("invalid-timezone", "Invalid IANA timezone: " + tz);
        }
    }
}
