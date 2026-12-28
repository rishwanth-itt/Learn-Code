package com.teaworks.service;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.AuditAction;
import com.teaworks.model.Role;
import com.teaworks.model.User;
import com.teaworks.repository.UserRepository;
import com.teaworks.util.PasswordHasher;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final AuthService authService;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, AuthService authService, AuditService auditService) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.auditService = auditService;
    }

    public List<User> listAllUsers() {
        return userRepository.findAll();
    }

    public void createUser(String username, String fullName, Role role, String rawSecret, long managerId) {
        validateNewUserInputs(username, fullName, role, rawSecret);
        String trimmedUsername = username.trim();
        if (userRepository.findByUsername(trimmedUsername).isPresent()) {
            throw new ValidationException("Username already exists: " + trimmedUsername);
        }
        String hash = PasswordHasher.hash(rawSecret);
        userRepository.create(trimmedUsername, fullName.trim(), role, hash);
        User created = userRepository.findByUsername(trimmedUsername)
                .orElseThrow(() -> new IllegalStateException("Created user not found: " + trimmedUsername));
        auditService.recordUserChange(
                AuditAction.CREATE,
                created.getId(),
                null,
                "username=" + trimmedUsername + ", role=" + role,
                managerId,
                "Created user account"
        );
    }

    public void unlockUser(String username, long managerId) {
        User target = findUserOrThrow(username);
        if (!target.isLocked()) {
            throw new ValidationException("Account is not locked: " + target.getUsername());
        }
        userRepository.unlockAccount(target.getId());
        auditService.recordUserChange(
                AuditAction.UPDATE,
                target.getId(),
                "locked=true",
                "locked=false",
                managerId,
                "Unlocked by Manager"
        );
    }

    public void setUserActive(String username, boolean active, long managerId) {
        User target = findUserOrThrow(username);
        userRepository.updateActiveStatus(target.getId(), active);
        auditService.recordUserChange(
                AuditAction.UPDATE,
                target.getId(),
                "active=" + target.isActive(),
                "active=" + active,
                managerId,
                active ? "Activated by Manager" : "Deactivated by Manager"
        );
    }

    private void validateNewUserInputs(String username, String fullName, Role role, String rawSecret) {
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username cannot be empty.");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new ValidationException("Full name cannot be empty.");
        }
        if (role == null) {
            throw new ValidationException("Role is required.");
        }
        authService.validateNewSecretFormat(role, rawSecret);
    }

    private User findUserOrThrow(String username) {
        return userRepository.findByUsername(username.trim())
                .orElseThrow(() -> new ValidationException("User not found: " + username));
    }
}
