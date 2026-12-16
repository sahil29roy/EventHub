package com.eventhub.user.dto.request;

import com.eventhub.user.entity.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Administrative payload for updating a user's account status.
 */
@Schema(description = "Admin user status update request")
public record UpdateUserStatusRequest(

    @Schema(example = "SUSPENDED")
    @NotNull(message = "Status is required")
    UserStatus status
) {
}
