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

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, currencyRepository, refreshTokenRepository);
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
                "KHR", "DD/MM/YYYY", "1,234.56", "Asia/Phnom_Penh"
        ));

        assertThat(updated.baseCurrencyCode()).isEqualTo("KHR");
        assertThat(updated.timezone()).isEqualTo("Asia/Phnom_Penh");
    }

    @Test
    void updatePreferencesRejectsUnsupportedCurrency() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
        when(currencyRepository.existsByCodeAndActiveTrue("XYZ")).thenReturn(false);

        assertThatThrownBy(() -> userService.updatePreferences(userId, new UserDtos.UpdatePreferencesRequest(
                "XYZ", null, null, null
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
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId)).thenReturn(Optional.of(u));

        userService.deactivateAccount(userId);

        assertThat(u.getStatus()).isEqualTo(UserStatus.DEACTIVATED);
        assertThat(u.getDeactivatedAt()).isNotNull();
        verify(refreshTokenRepository).revokeAllByUserId(eq(userId), any());
    }
}
