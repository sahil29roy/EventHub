package com.eventhub.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Authentication response containing issued JWT access token, opaque refresh token, and user summary.
 */
@Schema(description = "Authentication token bundle and user profile")
public record AuthResponse(
    String accessToken,
    String refreshToken,
    String tokenType,
    long expiresIn,
    UserResponse user
) {
    public static AuthResponse bearer(String accessToken, String refreshToken, long expiresInSeconds, UserResponse user) {
        return new AuthResponse(accessToken, refreshToken, "Bearer", expiresInSeconds, user);
    }
}
