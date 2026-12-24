package com.finora.auth;

import com.finora.category.DefaultCategorySeeder;
import com.finora.common.config.FinoraSecurityProperties;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import com.finora.common.security.JwtService;
import com.finora.user.User;
import com.finora.user.UserRepository;
import com.finora.user.UserStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final CurrencyRepository currencyRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final DefaultCategorySeeder defaultCategorySeeder;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final FinoraSecurityProperties securityProperties;
    private final Optional<JavaMailSender> mailSender;
    private final String mailFrom;

    public AuthService(
            UserRepository userRepository,
            CurrencyRepository currencyRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            DefaultCategorySeeder defaultCategorySeeder,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            FinoraSecurityProperties securityProperties,
            Optional<JavaMailSender> mailSender,
            @Value("${finora.mail.from:no-reply@finora.local}") String mailFrom
    ) {
        this.userRepository = userRepository;
        this.currencyRepository = currencyRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.defaultCategorySeeder = defaultCategorySeeder;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.securityProperties = securityProperties;
        this.mailSender = mailSender;
        this.mailFrom = mailFrom;
    }

    public record SessionResult(AuthDtos.AuthResponse response, String rawRefreshToken) {}

    @Transactional
    public SessionResult register(AuthDtos.RegisterRequest request) {
        if (!request.password().equals(request.passwordConfirmation())) {
            throw FinoraException.badRequest("password-mismatch", "Password and password confirmation do not match.");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw FinoraException.conflict("email-already-exists", "An account with this email address already exists.");
        }

        String baseCurrency = (request.baseCurrencyCode() == null || request.baseCurrencyCode().isBlank())
                ? "USD"
                : request.baseCurrencyCode().trim().toUpperCase();
        if (!currencyRepository.existsByCodeAndActiveTrue(baseCurrency)) {
            throw FinoraException.badRequest("invalid-currency", "Unsupported base currency: " + baseCurrency);
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setBaseCurrencyCode(baseCurrency);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.save(user);

        defaultCategorySeeder.seedForUser(user.getId());

        return issueSession(user);
    }

    @Transactional
    public SessionResult login(AuthDtos.LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> FinoraException.unauthorized("invalid-credentials", "Invalid email or password."));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw FinoraException.unauthorized("account-deactivated", "This account has been deactivated.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw FinoraException.unauthorized("invalid-credentials", "Invalid email or password.");
        }

        return issueSession(user);
    }

    @Transactional
    public SessionResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw FinoraException.unauthorized("missing-refresh-token", "Refresh token is missing.");
        }

        String tokenHash = sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> FinoraException.unauthorized("invalid-refresh-token", "Refresh token is invalid or expired."));

        if (!existing.isActive()) {
            throw FinoraException.unauthorized("invalid-refresh-token", "Refresh token is invalid or expired.");
        }

        User user = userRepository.findById(existing.getUserId())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> FinoraException.unauthorized("account-inactive", "User account is not active."));

        // Rotate refresh token: revoke the old token and issue a fresh pair
        existing.setRevokedAt(Instant.now());
        refreshTokenRepository.save(existing);

        return issueSession(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String tokenHash = sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional
    public void requestPasswordReset(AuthDtos.ForgotPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    String rawToken = generateOpaqueToken();
                    PasswordResetToken resetToken = new PasswordResetToken();
                    resetToken.setUserId(user.getId());
                    resetToken.setTokenHash(sha256Hex(rawToken));
                    resetToken.setExpiresAt(Instant.now().plus(Duration.ofMinutes(30)));
                    passwordResetTokenRepository.save(resetToken);

                    sendPasswordResetEmail(user.getEmail(), rawToken);
                });
    }

    @Transactional
    public void resetPassword(AuthDtos.ResetPasswordRequest request) {
        if (!request.newPassword().equals(request.passwordConfirmation())) {
            throw FinoraException.badRequest("password-mismatch", "Password and password confirmation do not match.");
        }

        String tokenHash = sha256Hex(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> FinoraException.badRequest("invalid-reset-token", "Password reset token is invalid or expired."));

        if (!resetToken.isValid()) {
            throw FinoraException.badRequest("invalid-reset-token", "Password reset token is invalid or expired.");
        }

        User user = userRepository.findById(resetToken.getUserId())
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        resetToken.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(resetToken);

        refreshTokenRepository.revokeAllByUserId(user.getId(), Instant.now());
    }

    private SessionResult issueSession(User user) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
        String rawRefreshToken = generateOpaqueToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUserId(user.getId());
        refreshToken.setTokenHash(sha256Hex(rawRefreshToken));
        refreshToken.setExpiresAt(Instant.now().plus(Duration.ofDays(securityProperties.getRefreshTokenExpirationDays())));
        refreshTokenRepository.save(refreshToken);

        var summary = new AuthDtos.AuthUserSummary(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole() != null ? user.getRole().name() : "USER",
                user.getBaseCurrencyCode(),
                user.getTimezone(),
                user.getPreferredLanguage()
        );
        var response = new AuthDtos.AuthResponse(
                accessToken,
                securityProperties.getAccessTokenExpirationMs() / 1000L,
                summary
        );
        return new SessionResult(response, rawRefreshToken);
    }

    private void sendPasswordResetEmail(String recipient, String rawToken) {
        String resetUrl = securityProperties.getFrontendOrigin() + "/auth/reset-password?token=" + rawToken;
        if (mailSender.isEmpty()) {
            log.info("Password reset requested for {} (no SMTP configured).", recipient);
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(mailFrom);
            msg.setTo(recipient);
            msg.setSubject("Finora — Reset Your Password");
            msg.setText("You requested a password reset for your Finora account.\n\n"
                    + "Reset your password using this link (expires in 30 minutes):\n" + resetUrl + "\n\n"
                    + "If you did not request this, you can safely ignore this email.");
            mailSender.get().send(msg);
        } catch (Exception ex) {
            log.warn("Failed to deliver password reset email to {}: {}", recipient, ex.getMessage());
        }
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
