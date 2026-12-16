package com.eventhub.user.repository;

import com.eventhub.user.entity.Role;
import com.eventhub.user.entity.User;
import com.eventhub.user.entity.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository for managing {@link User} persistence.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    Page<User> findAllByRole(Role role, Pageable pageable);

    Page<User> findAllByStatus(UserStatus status, Pageable pageable);

    Page<User> findAllByRoleAndStatus(Role role, UserStatus status, Pageable pageable);
}
