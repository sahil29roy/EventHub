package com.eventhub.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Payload for updating the authenticated user's mutable profile fields.
 */
@Schema(description = "Profile update request")
public record UpdateProfileRequest(

    @Schema(example = "Jane")
    @NotBlank(message = "First name is required")
    @Size(min = 1, max = 100, message = "First name must be between 1 and 100 characters")
    String firstName,

    @Schema(example = "Smith")
    @NotBlank(message = "Last name is required")
    @Size(min = 1, max = 100, message = "Last name must be between 1 and 100 characters")
    String lastName,

    @Schema(example = "+1-555-0142", nullable = true)
    @Size(max = 20, message = "Phone number must not exceed 20 characters")
    @Pattern(
        regexp = "^$|^[+]?[0-9\\s()-]{7,20}$",
        message = "Phone number format is invalid"
    )
    String phone
) {
}
