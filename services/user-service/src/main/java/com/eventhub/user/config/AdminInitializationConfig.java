package com.eventhub.user.config;

import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import com.eventhub.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Idempotently provisions the initial ADMIN user from environment variables when no admin exists.
 */
@Component
public class AdminInitializationConfig implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializationConfig.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminInitProperties adminInitProperties;

    public AdminInitializationConfig(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AdminInitProperties adminInitProperties
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminInitProperties = adminInitProperties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(adminInitProperties.email()) || !StringUtils.hasText(adminInitProperties.password())) {
            log.info("Initial administrator provisioning skipped: ADMIN_EMAIL or ADMIN_PASSWORD not configured.");
            return;
        }

        if (userRepository.existsByRole(Role.ADMIN)) {
            log.debug("Initial administrator provisioning skipped: an ADMIN user already exists.");
            return;
        }

        String normalizedEmail = adminInitProperties.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.warn("Initial administrator provisioning skipped: configured email is already registered.");
            return;
        }

        User admin = new User();
        admin.setFirstName(StringUtils.hasText(adminInitProperties.firstName())
            ? adminInitProperties.firstName().trim()
            : "System");
        admin.setLastName(StringUtils.hasText(adminInitProperties.lastName())
            ? adminInitProperties.lastName().trim()
            : "Administrator");
        admin.setEmail(normalizedEmail);
        admin.setPassword(passwordEncoder.encode(adminInitProperties.password()));
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setEmailVerified(true);

        userRepository.save(admin);
        log.info("Initial administrator account provisioned successfully.");
    }
}
