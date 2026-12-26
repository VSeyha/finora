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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private final UserInviteRepository userInviteRepository;
    private final DefaultCategorySeeder defaultCategorySeeder;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final FinoraSecurityProperties securityProperties;
    private final EmailService emailService;

    public AuthService(
            UserRepository userRepository,
            CurrencyRepository currencyRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            UserInviteRepository userInviteRepository,
            DefaultCategorySeeder defaultCategorySeeder,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            FinoraSecurityProperties securityProperties,
            EmailService emailService
    ) {
        this.userRepository = userRepository;
        this.currencyRepository = currencyRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.userInviteRepository = userInviteRepository;
        this.defaultCategorySeeder = defaultCategorySeeder;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.securityProperties = securityProperties;
        this.emailService = emailService;
    }

    public record SessionResult(AuthDtos.AuthResponse response, String rawRefreshToken) {}
    public record RegisterResult(AuthDtos.RegisterResponse response, String rawRefreshToken) {}

    @Transactional(readOnly = true)
    public AuthDtos.InviteValidationResponse validateInvite(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return new AuthDtos.InviteValidationResponse(false, null, null, null, "Invite link is missing.");
        }
        Optional<UserInvite> maybeInvite = userInviteRepository.findByTokenHash(sha256Hex(rawToken.trim()));
        if (maybeInvite.isEmpty()) {
            return new AuthDtos.InviteValidationResponse(false, null, null, null, "Invite link is invalid.");
        }
        UserInvite invite = maybeInvite.get();
        if (invite.getUsedAt() != null) {
            return new AuthDtos.InviteValidationResponse(false, null, null, invite.getExpiresAt(), "This invite link has already been used.");
        }
        if (invite.getRevokedAt() != null) {
            return new AuthDtos.InviteValidationResponse(false, null, null, invite.getExpiresAt(), "This invite link has been revoked.");
        }
        if (!invite.getExpiresAt().isAfter(Instant.now())) {
            return new AuthDtos.InviteValidationResponse(false, null, null, invite.getExpiresAt(), "This invite link has expired.");
        }
        return new AuthDtos.InviteValidationResponse(
                true,
                invite.getEmail(),
                invite.getRole().name(),
                invite.getExpiresAt(),
                "Valid invite link."
        );
    }

    @Transactional
    public RegisterResult register(AuthDtos.RegisterRequest request) {
        if (!request.password().equals(request.passwordConfirmation())) {
            throw FinoraException.badRequest("password-mismatch", "Password and password confirmation do not match.");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        if (normalizedEmail.length() < 2 || normalizedEmail.length() > 255) {
            throw FinoraException.badRequest("invalid-username", "Username must be between 2 and 255 characters.");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw FinoraException.conflict("email-already-exists", "An account with this username already exists.");
        }

        String baseCurrency = (request.baseCurrencyCode() == null || request.baseCurrencyCode().isBlank())
                ? "USD"
                : request.baseCurrencyCode().trim().toUpperCase();
        if (!currencyRepository.existsByCodeAndActiveTrue(baseCurrency)) {
            throw FinoraException.badRequest("invalid-currency", "Unsupported base currency: " + baseCurrency);
        }

        boolean hasInvite = request.inviteToken() != null && !request.inviteToken().isBlank();
        UserInvite invite = null;
        if (hasInvite) {
            invite = userInviteRepository.findByTokenHash(sha256Hex(request.inviteToken().trim()))
                    .orElseThrow(() -> FinoraException.badRequest("invalid-invite", "Invite link is invalid or expired."));
            if (!invite.isUsable()) {
                throw FinoraException.badRequest("invalid-invite", "Invite link is expired, revoked, or already used.");
            }
            if (invite.getEmail() != null && !invite.getEmail().isBlank()
                    && !invite.getEmail().trim().equalsIgnoreCase(normalizedEmail)) {
                throw FinoraException.badRequest(
                        "invite-email-mismatch",
                        "This invite link is restricted to " + invite.getEmail() + "."
                );
            }
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setBaseCurrencyCode(baseCurrency);

        if (invite != null) {
            // Option 2: Valid admin invite activates the account immediately
            user.setRole(invite.getRole());
            user.setStatus(UserStatus.ACTIVE);
            user = userRepository.save(user);

            invite.setUsedAt(Instant.now());
            invite.setUsedBy(user.getId());
            userInviteRepository.save(invite);

            defaultCategorySeeder.seedForUser(user.getId());
            SessionResult session = issueSession(user);
            return new RegisterResult(
                    new AuthDtos.RegisterResponse(UserStatus.ACTIVE.name(), "Account created via invite.", session.response()),
                    session.rawRefreshToken()
            );
        }

        // Option 3: No invite token -> create PENDING access request awaiting admin approval
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.PENDING);
        if (request.requestNote() != null && !request.requestNote().isBlank()) {
            user.setRequestNote(request.requestNote().trim());
        }
        user = userRepository.save(user);
        defaultCategorySeeder.seedForUser(user.getId());

        return new RegisterResult(
                new AuthDtos.RegisterResponse(
                        UserStatus.PENDING.name(),
                        "Your access request has been submitted and is waiting for administrator approval.",
                        null
                ),
                null
        );
    }

    @Transactional
    public SessionResult login(AuthDtos.LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> FinoraException.unauthorized("invalid-credentials", "Invalid username or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw FinoraException.unauthorized("invalid-credentials", "Invalid username or password.");
        }

        if (user.getStatus() == UserStatus.PENDING) {
            throw FinoraException.forbidden("account-pending", "Your account is pending administrator approval.");
        }
        if (user.getStatus() == UserStatus.REJECTED) {
            throw FinoraException.forbidden("account-rejected", "Your access request was declined by an administrator.");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw FinoraException.unauthorized("account-deactivated", "This account has been deactivated.");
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

    @Transactional(readOnly = true)
    public AuthDtos.ResetTokenValidationResponse validateResetToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return new AuthDtos.ResetTokenValidationResponse(false, null, "Password reset link is missing.");
        }
        Optional<PasswordResetToken> maybeToken = passwordResetTokenRepository.findByTokenHash(sha256Hex(rawToken.trim()));
        if (maybeToken.isEmpty()) {
            return new AuthDtos.ResetTokenValidationResponse(false, null, "Password reset link is invalid.");
        }
        PasswordResetToken token = maybeToken.get();
        if (token.getUsedAt() != null) {
            return new AuthDtos.ResetTokenValidationResponse(false, token.getExpiresAt(), "This password reset link has already been used.");
        }
        if (!token.getExpiresAt().isAfter(Instant.now())) {
            return new AuthDtos.ResetTokenValidationResponse(false, token.getExpiresAt(), "This password reset link has expired. Please request a new one.");
        }
        return new AuthDtos.ResetTokenValidationResponse(true, token.getExpiresAt(), "Reset link is valid.");
    }

    @Transactional
    public void requestPasswordReset(AuthDtos.ForgotPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    if (!looksLikeEmail(user.getEmail())) {
                        log.warn("Password reset requested for non-email username '{}'; skipping email delivery.",
                                user.getEmail());
                        return;
                    }
                    Instant now = Instant.now();
                    passwordResetTokenRepository.invalidateAllActiveByUserId(user.getId(), now);

                    String rawToken = generateOpaqueToken();
                    PasswordResetToken resetToken = new PasswordResetToken();
                    resetToken.setUserId(user.getId());
                    resetToken.setTokenHash(sha256Hex(rawToken));
                    resetToken.setExpiresAt(now.plus(Duration.ofMinutes(30)));
                    passwordResetTokenRepository.save(resetToken);

                    String resetUrl = resolvePrimaryFrontendOrigin() + "/auth/reset-password?token=" + rawToken;
                    boolean sent = emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), resetUrl);
                    if (!sent) {
                        log.warn("Password reset token generated for {} but email delivery failed (provider={}).",
                                user.getEmail(), emailService.resolveProvider());
                    }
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

    String resolvePrimaryFrontendOrigin() {
        String raw = securityProperties.getFrontendOrigin();
        if (raw == null || raw.isBlank()) {
            return "http://localhost:3000";
        }
        String primary = raw.split(",")[0].trim();
        if (primary.isBlank()) {
            return "http://localhost:3000";
        }
        return primary.endsWith("/") ? primary.substring(0, primary.length() - 1) : primary;
    }

    static boolean looksLikeEmail(String value) {
        if (value == null) return false;
        String trimmed = value.trim();
        int at = trimmed.indexOf('@');
        return at > 0 && at == trimmed.lastIndexOf('@') && at < trimmed.length() - 1 && !trimmed.contains(" ");
    }

    public static String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
