package com.eventhub.user.service;

import com.eventhub.user.dto.request.LoginRequest;
import com.eventhub.user.dto.request.RefreshTokenRequest;
import com.eventhub.user.dto.request.RegisterRequest;
import com.eventhub.user.dto.response.AuthResponse;
import com.eventhub.user.dto.response.MessageResponse;
import com.eventhub.user.dto.response.UserResponse;
import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.exception.DuplicateEmailException;
import com.eventhub.user.exception.ForbiddenOperationException;
import com.eventhub.user.exception.InvalidPasswordException;
import com.eventhub.user.exception.UserNotFoundException;
import com.eventhub.user.mapper.UserMapper;
import com.eventhub.user.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * Handles registration, credential authentication, token issuance, refresh rotation, and logout.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserMapper userMapper;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        RefreshTokenService refreshTokenService,
        UserMapper userMapper
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.userMapper = userMapper;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new ForbiddenOperationException("Self-registration as ADMIN is not permitted");
        }
        if (!request.password().equals(request.confirmPassword())) {
            throw new InvalidPasswordException("Password and confirmation password do not match");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email already exists");
        }

        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setPhone(StringUtils.hasText(request.phone()) ? request.phone().trim() : null);
        user.setRole(request.role() != null ? request.role() : Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(false);

        User savedUser = userRepository.save(user);
        return issueTokens(savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
            .orElseThrow(() -> new UserNotFoundException("User not found"));
        return issueTokens(user);
    }

    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshTokenService.RotatedToken rotated = refreshTokenService.rotateRefreshToken(request.refreshToken());
        String accessToken = jwtService.generateAccessToken(rotated.user());
        return AuthResponse.bearer(
            accessToken,
            rotated.rawRefreshToken(),
            jwtService.getAccessExpirationSeconds(),
            userMapper.toResponse(rotated.user())
        );
    }

    @Transactional
    public MessageResponse logout(UUID userId, RefreshTokenRequest request) {
        if (request != null && StringUtils.hasText(request.refreshToken())) {
            refreshTokenService.revokeTokenForUser(request.refreshToken(), userId);
        } else {
            refreshTokenService.revokeAllActiveTokensForUser(userId);
        }
        return new MessageResponse("Logged out successfully");
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new UserNotFoundException("User not found"));
        return userMapper.toResponse(user);
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = refreshTokenService.createRefreshToken(user);
        return AuthResponse.bearer(
            accessToken,
            refreshToken,
            jwtService.getAccessExpirationSeconds(),
            userMapper.toResponse(user)
        );
    }
}
