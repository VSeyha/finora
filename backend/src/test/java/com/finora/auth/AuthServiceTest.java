package com.finora.auth;

import com.finora.category.DefaultCategorySeeder;
import com.finora.common.config.FinoraSecurityProperties;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import com.finora.common.mail.EmailService;
import com.finora.common.security.JwtService;
import com.finora.user.User;
import com.finora.user.UserRepository;
import com.finora.user.UserRole;
import com.finora.user.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private UserInviteRepository userInviteRepository;
    @Mock private DefaultCategorySeeder defaultCategorySeeder;
    @Mock private EmailService emailService;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        FinoraSecurityProperties props = new FinoraSecurityProperties();
        props.setJwtSecret("finora-unit-test-secret-key-at-least-256-bits-long-2026-abcdef");
        props.setAccessTokenExpirationMs(900_000L);
        props.setRefreshTokenExpirationDays(14);
        props.setFrontendOrigin("https://finora.vercel.app/, http://localhost:3000");

        passwordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        jwtService = new JwtService(props);
        authService = new AuthService(
                userRepository,
                currencyRepository,
                refreshTokenRepository,
                passwordResetTokenRepository,
                userInviteRepository,
                defaultCategorySeeder,
                passwordEncoder,
                jwtService,
                props,
                emailService
        );
    }

    @Test
    void registerWithValidInviteActivatesUserImmediatelyAndMarksInviteUsed() {
        String rawInvite = "invite-secret-token-123";
        UserInvite invite = new UserInvite();
        invite.setId(UUID.randomUUID());
        invite.setTokenHash(AuthService.sha256Hex(rawInvite));
        invite.setEmail("seyha@finora.app");
        invite.setRole(UserRole.USER);
        invite.setExpiresAt(Instant.now().plusSeconds(3600));

        var req = new AuthDtos.RegisterRequest(
                "Seyha Vet", "Seyha@Finora.app", "StrongPass1", "StrongPass1", "USD", rawInvite, null
        );
        when(userRepository.existsByEmailIgnoreCase("seyha@finora.app")).thenReturn(false);
        when(currencyRepository.existsByCodeAndActiveTrue("USD")).thenReturn(true);
        when(userInviteRepository.findByTokenHash(AuthService.sha256Hex(rawInvite))).thenReturn(Optional.of(invite));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        AuthService.RegisterResult result = authService.register(req);

        assertThat(result.response().status()).isEqualTo("ACTIVE");
        assertThat(result.response().auth()).isNotNull();
        assertThat(result.response().auth().accessToken()).isNotBlank();
        assertThat(result.rawRefreshToken()).isNotBlank();
        assertThat(invite.getUsedAt()).isNotNull();
        assertThat(jwtService.parseAccessToken(result.response().auth().accessToken())).isPresent();
        verify(defaultCategorySeeder).seedForUser(result.response().auth().user().id());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
        verify(userInviteRepository).save(invite);
    }

    @Test
    void registerWithoutInviteCreatesPendingAccessRequestWithoutSession() {
        var req = new AuthDtos.RegisterRequest(
                "Dara Sok", "dara@finora.app", "StrongPass1", "StrongPass1", "KHR", null, "Team member request"
        );
        when(userRepository.existsByEmailIgnoreCase("dara@finora.app")).thenReturn(false);
        when(currencyRepository.existsByCodeAndActiveTrue("KHR")).thenReturn(true);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        AuthService.RegisterResult result = authService.register(req);

        assertThat(result.response().status()).isEqualTo("PENDING");
        assertThat(result.response().auth()).isNull();
        assertThat(result.rawRefreshToken()).isNull();
        verify(refreshTokenRepository, never()).save(any());
        verify(defaultCategorySeeder).seedForUser(any(UUID.class));
    }

    @Test
    void registerRejectsExpiredInvite() {
        String rawInvite = "expired-invite-token";
        UserInvite invite = new UserInvite();
        invite.setTokenHash(AuthService.sha256Hex(rawInvite));
        invite.setRole(UserRole.USER);
        invite.setExpiresAt(Instant.now().minusSeconds(60));

        var req = new AuthDtos.RegisterRequest(
                "Seyha Vet", "new@finora.app", "StrongPass1", "StrongPass1", "USD", rawInvite, null
        );
        when(userRepository.existsByEmailIgnoreCase("new@finora.app")).thenReturn(false);
        when(currencyRepository.existsByCodeAndActiveTrue("USD")).thenReturn(true);
        when(userInviteRepository.findByTokenHash(AuthService.sha256Hex(rawInvite))).thenReturn(Optional.of(invite));

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        var req = new AuthDtos.RegisterRequest("Seyha Vet", "dup@finora.app", "StrongPass1", "StrongPass1", "USD", null, null);
        when(userRepository.existsByEmailIgnoreCase("dup@finora.app")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void registerRejectsPasswordMismatch() {
        var req = new AuthDtos.RegisterRequest("Seyha Vet", "new@finora.app", "StrongPass1", "Different1", "USD", null, null);

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void loginRejectsWrongPassword() {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setEmail("user@finora.app");
        u.setPasswordHash(passwordEncoder.encode("CorrectPass1"));
        u.setStatus(UserStatus.ACTIVE);
        when(userRepository.findByEmailIgnoreCase("user@finora.app")).thenReturn(Optional.of(u));

        assertThatThrownBy(() -> authService.login(new AuthDtos.LoginRequest("user@finora.app", "WrongPass1")))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginRejectsPendingUserWithForbidden() {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setEmail("pending@finora.app");
        u.setPasswordHash(passwordEncoder.encode("CorrectPass1"));
        u.setStatus(UserStatus.PENDING);
        when(userRepository.findByEmailIgnoreCase("pending@finora.app")).thenReturn(Optional.of(u));

        assertThatThrownBy(() -> authService.login(new AuthDtos.LoginRequest("pending@finora.app", "CorrectPass1")))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void refreshRotatesTokenAndRevokesPrevious() {
        UUID userId = UUID.randomUUID();
        String rawOld = "old-raw-refresh-token";
        RefreshToken stored = new RefreshToken();
        stored.setUserId(userId);
        stored.setTokenHash(AuthService.sha256Hex(rawOld));
        stored.setExpiresAt(Instant.now().plusSeconds(3600));

        User u = new User();
        u.setId(userId);
        u.setFullName("Seyha Vet");
        u.setEmail("user@finora.app");
        u.setBaseCurrencyCode("USD");
        u.setStatus(UserStatus.ACTIVE);

        when(refreshTokenRepository.findByTokenHash(AuthService.sha256Hex(rawOld))).thenReturn(Optional.of(stored));
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));

        AuthService.SessionResult rotated = authService.refresh(rawOld);

        assertThat(stored.getRevokedAt()).isNotNull();
        assertThat(rotated.rawRefreshToken()).isNotEqualTo(rawOld);
        assertThat(rotated.response().accessToken()).isNotBlank();
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void requestPasswordResetInvalidatesPriorTokensAndSendsCleanPrimaryOriginUrl() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setFullName("Seyha Vet");
        u.setEmail("seyha@finora.app");
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmailIgnoreCase("seyha@finora.app")).thenReturn(Optional.of(u));
        when(emailService.sendPasswordResetEmail(any(), any(), any())).thenReturn(true);

        authService.requestPasswordReset(new AuthDtos.ForgotPasswordRequest("  Seyha@Finora.app "));

        verify(passwordResetTokenRepository).invalidateAllActiveByUserId(eq(userId), any(Instant.class));
        verify(passwordResetTokenRepository).save(any(PasswordResetToken.class));

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetEmail(eq("seyha@finora.app"), eq("Seyha Vet"), urlCaptor.capture());
        assertThat(urlCaptor.getValue()).startsWith("https://finora.vercel.app/auth/reset-password?token=");
        assertThat(urlCaptor.getValue()).doesNotContain(",");
        assertThat(urlCaptor.getValue()).doesNotContain("//auth");
    }

    @Test
    void validateAndCompletePasswordResetUpdatesPasswordAndRevokesSessions() {
        UUID userId = UUID.randomUUID();
        String rawToken = "valid-reset-token-abc";
        PasswordResetToken stored = new PasswordResetToken();
        stored.setUserId(userId);
        stored.setTokenHash(AuthService.sha256Hex(rawToken));
        stored.setExpiresAt(Instant.now().plusSeconds(1200));

        User u = new User();
        u.setId(userId);
        u.setEmail("seyha@finora.app");
        u.setPasswordHash(passwordEncoder.encode("OldPass123"));
        u.setStatus(UserStatus.ACTIVE);

        when(passwordResetTokenRepository.findByTokenHash(AuthService.sha256Hex(rawToken))).thenReturn(Optional.of(stored));
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));

        AuthDtos.ResetTokenValidationResponse check = authService.validateResetToken(rawToken);
        assertThat(check.valid()).isTrue();

        authService.resetPassword(new AuthDtos.ResetPasswordRequest(rawToken, "NewStrongPass9", "NewStrongPass9"));

        assertThat(passwordEncoder.matches("NewStrongPass9", u.getPasswordHash())).isTrue();
        assertThat(stored.getUsedAt()).isNotNull();
        verify(refreshTokenRepository).revokeAllByUserId(eq(userId), any(Instant.class));
    }

    @Test
    void registerAndLoginAcceptFreeTextUsername() {
        var req = new AuthDtos.RegisterRequest(
                "Dara Sok", "  Dara Sok 01  ", "StrongPass1", "StrongPass1", "USD", null, null
        );
        when(userRepository.existsByEmailIgnoreCase("dara sok 01")).thenReturn(false);
        when(currencyRepository.existsByCodeAndActiveTrue("USD")).thenReturn(true);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        AuthService.RegisterResult result = authService.register(req);
        assertThat(result.response().status()).isEqualTo("PENDING");

        User activeUser = new User();
        activeUser.setId(UUID.randomUUID());
        activeUser.setFullName("Dara Sok");
        activeUser.setEmail("dara sok 01");
        activeUser.setPasswordHash(passwordEncoder.encode("StrongPass1"));
        activeUser.setBaseCurrencyCode("USD");
        activeUser.setStatus(UserStatus.ACTIVE);
        when(userRepository.findByEmailIgnoreCase("dara sok 01")).thenReturn(Optional.of(activeUser));

        AuthService.SessionResult session = authService.login(new AuthDtos.LoginRequest("Dara Sok 01", "StrongPass1"));
        assertThat(session.response().user().email()).isEqualTo("dara sok 01");
    }

    @Test
    void registerRejectsSingleCharacterTrimmedUsername() {
        var req = new AuthDtos.RegisterRequest(
                "Dara Sok", "  a  ", "StrongPass1", "StrongPass1", "USD", null, null
        );

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void requestPasswordResetSkipsEmailDeliveryForNonEmailUsername() {
        UUID userId = UUID.randomUUID();
        User u = new User();
        u.setId(userId);
        u.setFullName("Dara Sok");
        u.setEmail("dara_sok");
        u.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmailIgnoreCase("dara_sok")).thenReturn(Optional.of(u));

        authService.requestPasswordReset(new AuthDtos.ForgotPasswordRequest("dara_sok"));

        verify(passwordResetTokenRepository, never()).save(any());
        verify(emailService, never()).sendPasswordResetEmail(any(), any(), any());
    }
}
