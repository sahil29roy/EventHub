package com.eventhub.user.service;

import com.eventhub.user.dto.request.ChangePasswordRequest;
import com.eventhub.user.dto.request.UpdateProfileRequest;
import com.eventhub.user.dto.request.UpdateUserRoleRequest;
import com.eventhub.user.dto.request.UpdateUserStatusRequest;
import com.eventhub.user.dto.response.MessageResponse;
import com.eventhub.user.dto.response.PagedUserResponse;
import com.eventhub.user.dto.response.UserResponse;
import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.exception.ForbiddenOperationException;
import com.eventhub.user.exception.InvalidPasswordException;
import com.eventhub.user.exception.UserNotFoundException;
import com.eventhub.user.mapper.UserMapper;
import com.eventhub.user.repository.UserRepository;
import com.eventhub.user.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * Manages user profiles, password updates, account deactivation, and administrative user operations.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final UserMapper userMapper;

    public UserService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        RefreshTokenService refreshTokenService,
        UserMapper userMapper
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public UserResponse getMyProfile(UUID userId) {
        return userMapper.toResponse(findUserOrThrow(userId));
    }

    @Transactional
    public UserResponse updateMyProfile(UUID userId, UpdateProfileRequest request) {
        User user = findUserOrThrow(userId);
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(StringUtils.hasText(request.phone()) ? request.phone().trim() : null);
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public MessageResponse changePassword(UUID userId, ChangePasswordRequest request) {
        User user = findUserOrThrow(userId);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new InvalidPasswordException("Current password is incorrect");
        }
        if (!request.newPassword().equals(request.confirmNewPassword())) {
            throw new InvalidPasswordException("New password and confirmation password do not match");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new InvalidPasswordException("New password must be different from the current password");
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenService.revokeAllActiveTokensForUser(userId);
        return new MessageResponse("Password changed successfully");
    }

    @Transactional
    public MessageResponse deactivateMyAccount(UUID userId) {
        User user = findUserOrThrow(userId);
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        refreshTokenService.revokeAllActiveTokensForUser(userId);
        return new MessageResponse("Account deactivated successfully");
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID targetUserId, UserPrincipal requester) {
        if (requester.getRole() != Role.ADMIN && !requester.getId().equals(targetUserId)) {
            throw new ForbiddenOperationException("You do not have permission to view this user profile");
        }
        return userMapper.toResponse(findUserOrThrow(targetUserId));
    }

    @Transactional(readOnly = true)
    public PagedUserResponse listUsers(Role role, UserStatus status, Pageable pageable) {
        Page<User> page;
        if (role != null && status != null) {
            page = userRepository.findAllByRoleAndStatus(role, status, pageable);
        } else if (role != null) {
            page = userRepository.findAllByRole(role, pageable);
        } else if (status != null) {
            page = userRepository.findAllByStatus(status, pageable);
        } else {
            page = userRepository.findAll(pageable);
        }
        return PagedUserResponse.from(page.map(userMapper::toResponse));
    }

    @Transactional
    public UserResponse updateUserStatus(UUID targetUserId, UpdateUserStatusRequest request, UUID adminId) {
        if (adminId.equals(targetUserId) && request.status() != UserStatus.ACTIVE) {
            throw new ForbiddenOperationException("Administrators cannot deactivate or suspend their own account");
        }
        User user = findUserOrThrow(targetUserId);
        user.setStatus(request.status());
        User updated = userRepository.save(user);

        if (request.status() != UserStatus.ACTIVE) {
            refreshTokenService.revokeAllActiveTokensForUser(targetUserId);
        }
        return userMapper.toResponse(updated);
    }

    @Transactional
    public UserResponse updateUserRole(UUID targetUserId, UpdateUserRoleRequest request, UUID adminId) {
        if (adminId.equals(targetUserId)) {
            throw new ForbiddenOperationException("Users cannot change their own role");
        }
        User user = findUserOrThrow(targetUserId);
        user.setRole(request.role());
        return userMapper.toResponse(userRepository.save(user));
    }

    private User findUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new UserNotFoundException("User not found"));
    }
}
