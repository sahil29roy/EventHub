package com.eventhub.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Simple informational message response.
 */
@Schema(description = "Status message response")
public record MessageResponse(
    String message
) {
}
