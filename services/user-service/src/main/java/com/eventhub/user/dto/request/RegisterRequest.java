package com.eventhub.user.dto.request;

import com.eventhub.user.entity.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Payload for public user registration. ADMIN self-registration is strictly rejected server-side.
 */
@Schema(description = "User registration request")
public record RegisterRequest(

    @Schema(example = "Jane")
    @NotBlank(message = "First name is required")
    @Size(min = 1, max = 100, message = "First name must be between 1 and 100 characters")
    String firstName,

    @Schema(example = "Doe")
    @NotBlank(message = "Last name is required")
    @Size(min = 1, max = 100, message = "Last name must be between 1 and 100 characters")
    String lastName,

    @Schema(example = "jane.doe@example.com")
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    String email,

    @Schema(example = "StrongPass@123", description = "Minimum 8 characters with uppercase, lowercase, digit, and special character")
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&#^()_+=-]).+$",
        message = "Password must contain at least one uppercase letter, one lowercase letter, one digit, and one special character"
    )
    String password,

    @Schema(example = "StrongPass@123")
    @NotBlank(message = "Password confirmation is required")
    String confirmPassword,

    @Schema(example = "+1-555-0199", nullable = true)
    @Size(max = 20, message = "Phone number must not exceed 20 characters")
    @Pattern(
        regexp = "^$|^[+]?[0-9\\s()-]{7,20}$",
        message = "Phone number format is invalid"
    )
    String phone,

    @Schema(example = "CUSTOMER", description = "Optional role (CUSTOMER or ORGANIZER). Defaults to CUSTOMER; ADMIN is forbidden.", nullable = true)
    Role role
) {
}
