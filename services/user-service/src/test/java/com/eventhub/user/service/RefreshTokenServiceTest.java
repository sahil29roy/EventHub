package com.eventhub.user.service;

import com.eventhub.user.config.JwtProperties;
import com.eventhub.user.entity.RefreshToken;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.exception.ForbiddenOperationException;
import com.eventhub.user.exception.InvalidTokenException;
import com.eventhub.user.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(
            refreshTokenRepository,
            new JwtProperties("eventhub-test-secret-key-must-be-at-least-64-characters-long-12345", 900_000L, 604_800_000L)
        );
    }

    private User activeUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }

    @Test
    void createRefreshToken_storesHashNotPlaintext() {
        User user = activeUser();
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        String rawToken = refreshTokenService.createRefreshToken(user);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();

        assertNotEquals(rawToken, saved.getTokenHash());
        assertEquals(refreshTokenService.hashToken(rawToken), saved.getTokenHash());
        assertEquals(64, saved.getTokenHash().length());
    }

    @Test
    void rotateRefreshToken_revokesOldTokenAndIssuesReplacement() {
        User user = activeUser();
        String oldRaw = "old-opaque-token";
        RefreshToken existing = new RefreshToken();
        existing.setUser(user);
        existing.setTokenHash(refreshTokenService.hashToken(oldRaw));
        existing.setExpiresAt(Instant.now().plusSeconds(3600));

        when(refreshTokenRepository.findByTokenHash(existing.getTokenHash())).thenReturn(Optional.of(existing));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        RefreshTokenService.RotatedToken rotated = refreshTokenService.rotateRefreshToken(oldRaw);

        assertNotNull(existing.getRevokedAt());
        assertNotNull(rotated.rawRefreshToken());
        assertNotEquals(oldRaw, rotated.rawRefreshToken());
        assertEquals(user.getId(), rotated.user().getId());
    }

    @Test
    void rotateRefreshToken_revokedReuse_revokesAllUserTokens() {
        User user = activeUser();
        String reusedRaw = "reused-token";
        RefreshToken revoked = new RefreshToken();
        revoked.setUser(user);
        revoked.setTokenHash(refreshTokenService.hashToken(reusedRaw));
        revoked.setExpiresAt(Instant.now().plusSeconds(3600));
        revoked.setRevokedAt(Instant.now().minusSeconds(60));

        when(refreshTokenRepository.findByTokenHash(revoked.getTokenHash())).thenReturn(Optional.of(revoked));

        InvalidTokenException ex = assertThrows(
            InvalidTokenException.class,
            () -> refreshTokenService.rotateRefreshToken(reusedRaw)
        );

        assertEquals("Refresh token has been revoked", ex.getMessage());
        verify(refreshTokenRepository).revokeAllActiveByUserId(eq(user.getId()), any(Instant.class));
    }

    @Test
    void rotateRefreshToken_expiredToken_throwsInvalidTokenException() {
        User user = activeUser();
        String expiredRaw = "expired-token";
        RefreshToken expired = new RefreshToken();
        expired.setUser(user);
        expired.setTokenHash(refreshTokenService.hashToken(expiredRaw));
        expired.setExpiresAt(Instant.now().minusSeconds(10));

        when(refreshTokenRepository.findByTokenHash(expired.getTokenHash())).thenReturn(Optional.of(expired));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        InvalidTokenException ex = assertThrows(
            InvalidTokenException.class,
            () -> refreshTokenService.rotateRefreshToken(expiredRaw)
        );
        assertEquals("Refresh token has expired", ex.getMessage());
    }

    @Test
    void revokeTokenForUser_rejectsTokenOwnedByAnotherUser() {
        User owner = activeUser();
        UUID callerId = UUID.randomUUID();
        String raw = "someone-elses-token";
        RefreshToken token = new RefreshToken();
        token.setUser(owner);
        token.setTokenHash(refreshTokenService.hashToken(raw));
        token.setExpiresAt(Instant.now().plusSeconds(3600));

        when(refreshTokenRepository.findByTokenHash(token.getTokenHash())).thenReturn(Optional.of(token));

        assertThrows(
            ForbiddenOperationException.class,
            () -> refreshTokenService.revokeTokenForUser(raw, callerId)
        );
    }
}
