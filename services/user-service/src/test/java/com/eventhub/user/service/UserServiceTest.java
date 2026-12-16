package com.eventhub.user.service;

import com.eventhub.user.dto.request.ChangePasswordRequest;
import com.eventhub.user.dto.request.UpdateProfileRequest;
import com.eventhub.user.dto.request.UpdateUserRoleRequest;
import com.eventhub.user.dto.request.UpdateUserStatusRequest;
import com.eventhub.user.dto.response.UserResponse;
import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.exception.ForbiddenOperationException;
import com.eventhub.user.exception.InvalidPasswordException;
import com.eventhub.user.mapper.UserMapper;
import com.eventhub.user.repository.UserRepository;
import com.eventhub.user.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RefreshTokenService refreshTokenService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder, refreshTokenService, new UserMapper());
    }

    private User createUser(UUID id, Role role, UserStatus status) {
        User user = new User();
        user.setId(id);
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setEmail("jane@example.com");
        user.setPassword("$2a$10$encoded");
        user.setRole(role);
        user.setStatus(status);
        return user;
    }

    @Test
    void updateMyProfile_updatesAllowedFieldsOnly() {
        UUID userId = UUID.randomUUID();
        User user = createUser(userId, Role.CUSTOMER, UserStatus.ACTIVE);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse updated = userService.updateMyProfile(
            userId,
            new UpdateProfileRequest("Janet", "Smith", "+1-555-0100")
        );

        assertEquals("Janet", updated.firstName());
        assertEquals("Smith", updated.lastName());
        assertEquals("+1-555-0100", updated.phone());
        assertEquals(Role.CUSTOMER, updated.role());
    }

    @Test
    void changePassword_verifiesOldPasswordAndRevokesRefreshTokens() {
        UUID userId = UUID.randomUUID();
        User user = createUser(userId, Role.CUSTOMER, UserStatus.ACTIVE);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass@123", "$2a$10$encoded")).thenReturn(true);
        when(passwordEncoder.matches("NewPass@456", "$2a$10$encoded")).thenReturn(false);
        when(passwordEncoder.encode("NewPass@456")).thenReturn("$2a$10$newEncoded");

        userService.changePassword(userId, new ChangePasswordRequest("OldPass@123", "NewPass@456", "NewPass@456"));

        assertEquals("$2a$10$newEncoded", user.getPassword());
        verify(userRepository).save(user);
        verify(refreshTokenService).revokeAllActiveTokensForUser(userId);
    }

    @Test
    void changePassword_wrongCurrentPasswordThrows() {
        UUID userId = UUID.randomUUID();
        User user = createUser(userId, Role.CUSTOMER, UserStatus.ACTIVE);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Wrong@123", "$2a$10$encoded")).thenReturn(false);

        assertThrows(
            InvalidPasswordException.class,
            () -> userService.changePassword(userId, new ChangePasswordRequest("Wrong@123", "NewPass@456", "NewPass@456"))
        );
    }

    @Test
    void getUserById_deniesAccessToAnotherUsersProfileForNonAdmin() {
        UUID requesterId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UserPrincipal requester = new UserPrincipal(createUser(requesterId, Role.CUSTOMER, UserStatus.ACTIVE));

        assertThrows(ForbiddenOperationException.class, () -> userService.getUserById(targetId, requester));
    }

    @Test
    void updateUserStatus_suspendingRevokesTokens() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = createUser(targetId, Role.CUSTOMER, UserStatus.ACTIVE);
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = userService.updateUserStatus(
            targetId,
            new UpdateUserStatusRequest(UserStatus.SUSPENDED),
            adminId
        );

        assertEquals(UserStatus.SUSPENDED, res.status());
        verify(refreshTokenService).revokeAllActiveTokensForUser(targetId);
    }

    @Test
    void updateUserRole_preventsAdminChangingOwnRole() {
        UUID adminId = UUID.randomUUID();

        assertThrows(
            ForbiddenOperationException.class,
            () -> userService.updateUserRole(adminId, new UpdateUserRoleRequest(Role.CUSTOMER), adminId)
        );
    }
}
