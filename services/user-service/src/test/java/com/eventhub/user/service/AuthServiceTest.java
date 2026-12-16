package com.eventhub.user.service;

import com.eventhub.user.dto.request.LoginRequest;
import com.eventhub.user.dto.request.RefreshTokenRequest;
import com.eventhub.user.dto.request.RegisterRequest;
import com.eventhub.user.dto.response.AuthResponse;
import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.exception.DuplicateEmailException;
import com.eventhub.user.exception.ForbiddenOperationException;
import com.eventhub.user.exception.InvalidPasswordException;
import com.eventhub.user.mapper.UserMapper;
import com.eventhub.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
            userRepository,
            passwordEncoder,
            authenticationManager,
            jwtService,
            refreshTokenService,
            new UserMapper()
        );
    }

    @Test
    void register_defaultsToCustomerAndIssuesTokens() {
        RegisterRequest req = new RegisterRequest(
            "Jane", "Doe", "Jane.Doe@Example.com", "StrongPass@123", "StrongPass@123", null, null
        );
        when(userRepository.existsByEmailIgnoreCase("jane.doe@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass@123")).thenReturn("$2a$10$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(jwtService.generateAccessToken(any(User.class))).thenReturn("access-jwt");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);
        when(refreshTokenService.createRefreshToken(any(User.class))).thenReturn("refresh-raw");

        AuthResponse response = authService.register(req);

        assertEquals("access-jwt", response.accessToken());
        assertEquals("refresh-raw", response.refreshToken());
        assertEquals(Role.CUSTOMER, response.user().role());
        assertEquals("jane.doe@example.com", response.user().email());
    }

    @Test
    void register_rejectsAdminSelfRegistration() {
        RegisterRequest req = new RegisterRequest(
            "Mallory", "Evil", "mallory@example.com", "StrongPass@123", "StrongPass@123", null, Role.ADMIN
        );

        assertThrows(ForbiddenOperationException.class, () -> authService.register(req));
    }

    @Test
    void register_rejectsPasswordMismatch() {
        RegisterRequest req = new RegisterRequest(
            "Jane", "Doe", "jane@example.com", "StrongPass@123", "Mismatch@123", null, null
        );

        assertThrows(InvalidPasswordException.class, () -> authService.register(req));
    }

    @Test
    void register_rejectsDuplicateEmail() {
        RegisterRequest req = new RegisterRequest(
            "Jane", "Doe", "jane@example.com", "StrongPass@123", "StrongPass@123", null, null
        );
        when(userRepository.existsByEmailIgnoreCase("jane@example.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> authService.register(req));
    }

    @Test
    void login_successReturnsTokens() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("jane@example.com");
        user.setRole(Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByEmailIgnoreCase("jane@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(user)).thenReturn("access-jwt");
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);
        when(refreshTokenService.createRefreshToken(user)).thenReturn("refresh-raw");

        AuthResponse response = authService.login(new LoginRequest("Jane@example.com", "StrongPass@123"));

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        assertEquals("access-jwt", response.accessToken());
        assertEquals("refresh-raw", response.refreshToken());
    }

    @Test
    void login_invalidPasswordPropagatesBadCredentials() {
        when(authenticationManager.authenticate(any()))
            .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(
            BadCredentialsException.class,
            () -> authService.login(new LoginRequest("jane@example.com", "WrongPass!1"))
        );
    }

    @Test
    void logout_revokesProvidedToken() {
        UUID userId = UUID.randomUUID();
        authService.logout(userId, new RefreshTokenRequest("raw-token"));

        verify(refreshTokenService).revokeTokenForUser("raw-token", userId);
    }

    @Test
    void logout_withoutTokenRevokesAllUserTokens() {
        UUID userId = UUID.randomUUID();
        authService.logout(userId, null);

        verify(refreshTokenService).revokeAllActiveTokensForUser(userId);
    }
}
