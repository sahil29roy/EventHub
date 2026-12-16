package com.eventhub.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Payload for changing the authenticated user's password.
 */
@Schema(description = "Password change request")
public record ChangePasswordRequest(

    @Schema(example = "StrongPass@123")
    @NotBlank(message = "Current password is required")
    String currentPassword,

    @Schema(example = "NewStrongPass@456")
    @NotBlank(message = "New password is required")
    @Size(min = 8, max = 72, message = "New password must be between 8 and 72 characters")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&#^()_+=-]).+$",
        message = "New password must contain at least one uppercase letter, one lowercase letter, one digit, and one special character"
    )
    String newPassword,

    @Schema(example = "NewStrongPass@456")
    @NotBlank(message = "New password confirmation is required")
    String confirmNewPassword
) {
}
