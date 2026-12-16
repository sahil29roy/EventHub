package com.eventhub.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Paginated response wrapper for administrative user listings.
 */
@Schema(description = "Paginated user listing")
public record PagedUserResponse(
    List<UserResponse> content,
    int page,
    int size,
    long totalElements,
    int totalPages,
    boolean last
) {
    public static PagedUserResponse from(Page<UserResponse> pageData) {
        return new PagedUserResponse(
            pageData.getContent(),
            pageData.getNumber(),
            pageData.getSize(),
            pageData.getTotalElements(),
            pageData.getTotalPages(),
            pageData.isLast()
        );
    }
}
