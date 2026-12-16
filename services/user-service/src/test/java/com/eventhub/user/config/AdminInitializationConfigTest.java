package com.eventhub.user.config;

import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInitializationConfigTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void run_provisionsAdminWhenNoneExists() {
        AdminInitProperties props = new AdminInitProperties(
            "Admin@EventHub.local", "AdminPass@123", "System", "Admin"
        );
        AdminInitializationConfig runner = new AdminInitializationConfig(userRepository, passwordEncoder, props);

        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("admin@eventhub.local")).thenReturn(false);
        when(passwordEncoder.encode("AdminPass@123")).thenReturn("$2a$10$adminHash");

        runner.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("admin@eventhub.local", saved.getEmail());
        assertEquals(Role.ADMIN, saved.getRole());
        assertEquals(UserStatus.ACTIVE, saved.getStatus());
        assertTrue(saved.isEmailVerified());
    }

    @Test
    void run_skipsWhenAdminAlreadyExists() {
        AdminInitProperties props = new AdminInitProperties(
            "admin@eventhub.local", "AdminPass@123", "System", "Admin"
        );
        AdminInitializationConfig runner = new AdminInitializationConfig(userRepository, passwordEncoder, props);

        when(userRepository.existsByRole(Role.ADMIN)).thenReturn(true);

        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
    }

    @Test
    void run_skipsWhenCredentialsNotConfigured() {
        AdminInitProperties props = new AdminInitProperties("", "", "System", "Admin");
        AdminInitializationConfig runner = new AdminInitializationConfig(userRepository, passwordEncoder, props);

        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
    }
}
