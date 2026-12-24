package com.finora.user;

import com.finora.auth.RefreshTokenRepository;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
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

    public UserService(
            UserRepository userRepository,
            CurrencyRepository currencyRepository,
            RefreshTokenRepository refreshTokenRepository
    ) {
        this.userRepository = userRepository;
        this.currencyRepository = currencyRepository;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional(readOnly = true)
    public UserDtos.UserProfileResponse getProfile(UUID userId) {
        return UserDtos.UserProfileResponse.from(findActiveUser(userId));
    }

    @Transactional
    public UserDtos.UserProfileResponse updateProfile(UUID userId, UserDtos.UpdateProfileRequest request) {
        User user = findActiveUser(userId);
        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.profileImageUrl() != null) {
            user.setProfileImageUrl(request.profileImageUrl().isBlank() ? null : request.profileImageUrl().trim());
        }
        if (request.preferredLanguage() != null && !request.preferredLanguage().isBlank()) {
            user.setPreferredLanguage(request.preferredLanguage().trim());
        }
        if (request.timezone() != null && !request.timezone().isBlank()) {
            validateTimezone(request.timezone().trim());
            user.setTimezone(request.timezone().trim());
        }
        return UserDtos.UserProfileResponse.from(userRepository.save(user));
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
        return UserDtos.UserProfileResponse.from(userRepository.save(user));
    }

    @Transactional
    public void deactivateAccount(UUID userId) {
        User user = findActiveUser(userId);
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
