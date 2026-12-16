package com.eventhub.user.service;

import com.eventhub.user.config.JwtProperties;
import com.eventhub.user.entity.RefreshToken;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.exception.ForbiddenOperationException;
import com.eventhub.user.exception.InvalidTokenException;
import com.eventhub.user.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Manages cryptographically random refresh tokens, SHA-256 hashing, rotation, and reuse detection.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final int TOKEN_BYTE_LENGTH = 64;

    private final RefreshTokenRepository refreshTokenRepository;
    private final long refreshExpirationMs;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
        RefreshTokenRepository refreshTokenRepository,
        JwtProperties jwtProperties
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshExpirationMs = jwtProperties.refreshExpirationMs();
    }

    public record RotatedToken(User user, String rawRefreshToken) {
    }

    @Transactional
    public String createRefreshToken(User user) {
        String rawToken = generateRawToken();
        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setTokenHash(hashToken(rawToken));
        entity.setExpiresAt(Instant.now().plusMillis(refreshExpirationMs));
        refreshTokenRepository.save(entity);
        return rawToken;
    }

    /**
     * Rotates a valid refresh token and revokes all user sessions if revoked-token reuse is detected.
     */
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public RotatedToken rotateRefreshToken(String rawToken) {
        String tokenHash = hashToken(rawToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        User user = existing.getUser();

        if (existing.isRevoked()) {
            log.warn("Detected reuse of revoked refresh token for userId={}; revoking all active tokens.", user.getId());
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), Instant.now());
            throw new InvalidTokenException("Refresh token has been revoked");
        }

        if (existing.isExpired()) {
            existing.setRevokedAt(Instant.now());
            refreshTokenRepository.save(existing);
            throw new InvalidTokenException("Refresh token has expired");
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            existing.setRevokedAt(Instant.now());
            refreshTokenRepository.save(existing);
            throw new InvalidTokenException("User account is not active");
        }

        existing.setRevokedAt(Instant.now());
        refreshTokenRepository.save(existing);

        String replacementToken = createRefreshToken(user);
        return new RotatedToken(user, replacementToken);
    }

    @Transactional
    public void revokeTokenForUser(String rawToken, UUID userId) {
        String tokenHash = hashToken(rawToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new InvalidTokenException("Invalid refresh token"));

        if (!existing.getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("Refresh token does not belong to the authenticated user");
        }

        if (!existing.isRevoked()) {
            existing.setRevokedAt(Instant.now());
            refreshTokenRepository.save(existing);
        }
    }

    @Transactional
    public void revokeAllActiveTokensForUser(UUID userId) {
        refreshTokenRepository.revokeAllActiveByUserId(userId, Instant.now());
    }

    private String generateRawToken() {
        byte[] randomBytes = new byte[TOKEN_BYTE_LENGTH];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
