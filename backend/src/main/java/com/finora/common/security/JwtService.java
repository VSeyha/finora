package com.finora.common.security;

import com.finora.common.config.FinoraSecurityProperties;
import com.finora.user.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    private final FinoraSecurityProperties properties;

    public JwtService(FinoraSecurityProperties properties) {
        this.properties = properties;
    }

    private SecretKey signingKey() {
        byte[] keyBytes = properties.getJwtSecret().getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(UUID userId, String email) {
        return generateAccessToken(userId, email, UserRole.USER);
    }

    public String generateAccessToken(UUID userId, String email, UserRole role) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(properties.getAccessTokenExpirationMs());
        UserRole effectiveRole = role != null ? role : UserRole.USER;

        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("role", effectiveRole.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey())
                .compact();
    }

    public Optional<AuthenticatedUser> parseAccessToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            UUID userId = UUID.fromString(claims.getSubject());
            String email = claims.get("email", String.class);
            String rawRole = claims.get("role", String.class);
            UserRole role = (rawRole != null && !rawRole.isBlank()) ? UserRole.valueOf(rawRole) : UserRole.USER;
            return Optional.of(new AuthenticatedUser(userId, email, role));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
