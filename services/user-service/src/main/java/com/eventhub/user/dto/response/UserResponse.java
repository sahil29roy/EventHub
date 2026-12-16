package com.eventhub.user.dto.response;

import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Public-safe representation of a user profile without credential fields.
 */
@Schema(description = "User profile details")
public record UserResponse(
    UUID id,
    String firstName,
    String lastName,
    String email,
    String phone,
    Role role,
    UserStatus status,
    boolean emailVerified,
    Instant createdAt,
    Instant updatedAt
) {
}
