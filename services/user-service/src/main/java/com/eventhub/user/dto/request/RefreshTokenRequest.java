package com.eventhub.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Payload carrying an opaque refresh token for rotation or logout revocation.
 */
@Schema(description = "Refresh token request")
public record RefreshTokenRequest(

    @Schema(description = "Issued opaque refresh token")
    @NotBlank(message = "Refresh token is required")
    String refreshToken
) {
}
