package com.eventhub.user.dto.request;

import com.eventhub.user.entity.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Administrative payload for updating a user's assigned role.
 */
@Schema(description = "Admin user role update request")
public record UpdateUserRoleRequest(

    @Schema(example = "ORGANIZER")
    @NotNull(message = "Role is required")
    Role role
) {
}
