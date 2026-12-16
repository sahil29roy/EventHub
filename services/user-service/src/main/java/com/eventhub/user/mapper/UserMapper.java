package com.eventhub.user.mapper;

import com.eventhub.user.dto.response.UserResponse;
import com.eventhub.user.entity.User;
import org.springframework.stereotype.Component;

/**
 * Maps persistent {@link User} entities to API-safe {@link UserResponse} DTOs.
 */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
            user.getId(),
            user.getFirstName(),
            user.getLastName(),
            user.getEmail(),
            user.getPhone(),
            user.getRole(),
            user.getStatus(),
            user.isEmailVerified(),
            user.getCreatedAt(),
            user.getUpdatedAt()
        );
    }
}
