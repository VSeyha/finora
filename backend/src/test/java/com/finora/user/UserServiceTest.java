package com.finora.user;

import com.finora.auth.RefreshTokenRepository;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;

    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        userService = new UserService(
                userRepository,
                currencyRepository,
                refreshTokenRepository,
                passwordEncoder,
                "admin@finora.app"
        );
    }

    @Test
    void updateProfileUpdatesRegularUserNameEmailAndAvatar() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setFullName("Old Name");
        u.setEmail("seyha@finora.app");
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
        when(userRepository.existsByEmailIgnoreCase("seyha.new@finora.app")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var updated = userService.updateProfile(userId, new UserDtos.UpdateProfileRequest(
                "Seyha Vet", "seyha.new@finora.app", "https://example.com/avatar.png", null, null
        ));

        assertThat(updated.fullName()).isEqualTo("Seyha Vet");
        assertThat(updated.email()).isEqualTo("seyha.new@finora.app");
        assertThat(updated.profileImageUrl()).isEqualTo("https://example.com/avatar.png");
        assertThat(updated.defaultAdmin()).isFalse();
    }

    @Test
    void updateProfileRejectsDefaultFinoraAdmin() {
        UUID adminId = UUID.randomUUID();
        User admin = new User();
        admin.setId(adminId);
        admin.setFullName("Finora Admin");
        admin.setEmail("admin@finora.app");
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        assertThat(userService.getProfile(adminId).defaultAdmin()).isTrue();
        assertThatThrownBy(() -> userService.updateProfile(adminId, new UserDtos.UpdateProfileRequest(
                "Changed Admin", null, null, null, null
        )))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verify(userRepository, never()).save(any());
    }

    @Test
    void changePasswordUpdatesRegularUserAndBlocksDefaultAdmin() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setEmail("member@finora.app");
        u.setPasswordHash(passwordEncoder.encode("OldPass123"));
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));

        userService.changePassword(userId, new UserDtos.ChangePasswordRequest("OldPass123", "NewStrong9", "NewStrong9"));
        assertThat(passwordEncoder.matches("NewStrong9", u.getPasswordHash())).isTrue();

        UUID adminId = UUID.randomUUID();
        User admin = new User();
        admin.setId(adminId);
        admin.setEmail("admin@finora.app");
        admin.setPasswordHash(passwordEncoder.encode("AdminFinora2026"));
        admin.setStatus(UserStatus.ACTIVE);
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> userService.changePassword(adminId,
                new UserDtos.ChangePasswordRequest("AdminFinora2026", "NewAdmin99", "NewAdmin99")))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void updatePreferencesValidatesCurrencyAndTimezone() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setFullName("Seyha Vet");
        u.setEmail("seyha@finora.app");
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
        when(currencyRepository.existsByCodeAndActiveTrue("KHR")).thenReturn(true);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var updated = userService.updatePreferences(userId, new UserDtos.UpdatePreferencesRequest(
                "KHR", "DD/MM/YYYY", "1,234.56", "Asia/Phnom_Penh", "km"
        ));

        assertThat(updated.baseCurrencyCode()).isEqualTo("KHR");
        assertThat(updated.timezone()).isEqualTo("Asia/Phnom_Penh");
        assertThat(updated.preferredLanguage()).isEqualTo("km");
    }

    @Test
    void updatePreferencesRejectsUnsupportedCurrency() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setEmail("seyha@finora.app");
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
        when(currencyRepository.existsByCodeAndActiveTrue("XYZ")).thenReturn(false);

        assertThatThrownBy(() -> userService.updatePreferences(userId, new UserDtos.UpdatePreferencesRequest(
                "XYZ", null, null, null, null
        )))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void deactivateMarksUserDeactivatedAndRevokesTokens() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setEmail("seyha@finora.app");
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));

        userService.deactivateAccount(userId);

        assertThat(u.getStatus()).isEqualTo(UserStatus.DEACTIVATED);
        assertThat(u.getDeactivatedAt()).isNotNull();
        verify(refreshTokenRepository).revokeAllByUserId(eq(userId), any());
    }

    @Test
    void deactivateBlocksDefaultAdmin() {
        UUID adminId = UUID.randomUUID();
        User admin = new User();
        admin.setId(adminId);
        admin.setEmail("admin@finora.app");
        admin.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> userService.deactivateAccount(adminId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void updateProfileAcceptsFreeTextUsernameAndRejectsTooShortUsername() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setFullName("Seyha Vet");
        u.setEmail("seyha@finora.app");
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
        when(userRepository.existsByEmailIgnoreCase("seyha vet")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        var updated = userService.updateProfile(userId, new UserDtos.UpdateProfileRequest(
                null, "  Seyha Vet  ", null, null, null
        ));
        assertThat(updated.email()).isEqualTo("seyha vet");

        assertThatThrownBy(() -> userService.updateProfile(userId, new UserDtos.UpdateProfileRequest(
                null, " x ", null, null, null
        )))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
