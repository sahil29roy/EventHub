package com.eventhub.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Credentials payload for user authentication.
 */
@Schema(description = "User login request")
public record LoginRequest(

    @Schema(example = "jane.doe@example.com")
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    String email,

    @Schema(example = "StrongPass@123")
    @NotBlank(message = "Password is required")
    String password
) {
}
