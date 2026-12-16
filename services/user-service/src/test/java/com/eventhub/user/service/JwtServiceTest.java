package com.eventhub.user.service;

import com.eventhub.user.config.JwtProperties;
import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.exception.InvalidTokenException;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String VALID_SECRET = "eventhub-test-secret-key-must-be-at-least-64-characters-long-12345";

    private User sampleUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("alice@example.com");
        user.setRole(Role.CUSTOMER);
        return user;
    }

    @Test
    void generateAndValidateToken_returnsExpectedClaims() {
        JwtService jwtService = new JwtService(new JwtProperties(VALID_SECRET, 900_000L, 604_800_000L));
        User user = sampleUser();

        String token = jwtService.generateAccessToken(user);
        Claims claims = jwtService.parseAndValidate(token);

        assertEquals(user.getId(), jwtService.extractUserId(claims));
        assertEquals(Role.CUSTOMER, jwtService.extractRole(claims));
        assertEquals("alice@example.com", claims.get("email", String.class));
        assertTrue(claims.getExpiration().getTime() > claims.getIssuedAt().getTime());
    }

    @Test
    void parseAndValidate_rejectsExpiredToken() {
        JwtService jwtService = new JwtService(new JwtProperties(VALID_SECRET, -1_000L, 604_800_000L));
        String expiredToken = jwtService.generateAccessToken(sampleUser());

        InvalidTokenException ex = assertThrows(
            InvalidTokenException.class,
            () -> jwtService.parseAndValidate(expiredToken)
        );
        assertEquals("JWT access token has expired", ex.getMessage());
    }

    @Test
    void parseAndValidate_rejectsTokenSignedWithDifferentSecret() {
        JwtService issuer = new JwtService(new JwtProperties(VALID_SECRET, 900_000L, 604_800_000L));
        JwtService verifier = new JwtService(new JwtProperties(
            "different-test-secret-key-at-least-64-characters-long-abcdef123456",
            900_000L,
            604_800_000L
        ));
        String token = issuer.generateAccessToken(sampleUser());

        assertThrows(InvalidTokenException.class, () -> verifier.parseAndValidate(token));
    }

    @Test
    void constructor_rejectsShortSecret() {
        assertThrows(
            IllegalStateException.class,
            () -> new JwtService(new JwtProperties("too-short", 900_000L, 604_800_000L))
        );
    }
}
