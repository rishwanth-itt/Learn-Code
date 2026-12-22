package com.teaworks.service;

import com.teaworks.exception.AuthenticationException;
import com.teaworks.exception.ValidationException;
import com.teaworks.model.Role;
import com.teaworks.model.Session;
import com.teaworks.model.User;
import com.teaworks.repository.UserRepository;
import com.teaworks.util.PasswordHasher;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 3;
    private static final int MIN_PIN_LENGTH = 4;
    private static final int MAX_PIN_LENGTH = 6;

    private final UserRepository userRepository;
    private final AuditService auditService;

    public AuthService(UserRepository userRepository, AuditService auditService) {
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    public Session login(String username, String rawSecret) {
        User user = findUserOrThrow(username);
        ensureAccountCanLogin(user);
        verifySecretOrRecordFailure(user, rawSecret);
        resetFailedAttemptsIfNeeded(user);
        auditService.recordLogin(user.getId(), user.getUsername());
        return new Session(user);
    }

    public void changeSecret(User user, String currentSecret, String newSecret) {
        if (!PasswordHasher.verify(currentSecret, user.getPasswordHash())) {
            throw new AuthenticationException("Current password/PIN is incorrect.");
        }
        validateNewSecretFormat(user.getRole(), newSecret);
        String newHash = PasswordHasher.hash(newSecret);
        userRepository.updatePasswordHash(user.getId(), newHash);
        auditService.recordUserChange(
                com.teaworks.model.AuditAction.UPDATE,
                user.getId(),
                "password_hash=***",
                "password_hash=updated",
                user.getId(),
                "User changed own password/PIN"
        );
    }

    public void validateNewSecretFormat(Role role, String newSecret) {
        if (newSecret == null || newSecret.isBlank()) {
            throw new ValidationException("Password/PIN cannot be empty.");
        }
        if (role == Role.PLUCKER) {
            validatePinFormat(newSecret);
        }
    }

    private User findUserOrThrow(String username) {
        if (username == null || username.isBlank()) {
            throw new AuthenticationException("Username or Plucker ID is required.");
        }
        return userRepository.findByUsername(username.trim())
                .orElseThrow(() -> new AuthenticationException("Invalid credentials."));
    }

    private void ensureAccountCanLogin(User user) {
        if (!user.isActive()) {
            throw new AuthenticationException("Account is deactivated. Contact the Manager.");
        }
        if (user.isLocked()) {
            throw new AuthenticationException("Account is locked. Only the Manager can unlock it.");
        }
    }

    private void verifySecretOrRecordFailure(User user, String rawSecret) {
        if (PasswordHasher.verify(rawSecret, user.getPasswordHash())) {
            return;
        }
        int nextAttempts = user.getFailedAttempts() + 1;
        boolean shouldLock = nextAttempts >= MAX_FAILED_ATTEMPTS;
        userRepository.updateFailedAttempts(user.getId(), nextAttempts, shouldLock);
        if (shouldLock) {
            auditService.recordAccountLock(user.getId(), user.getUsername(), nextAttempts);
            throw new AuthenticationException(
                    "Account locked after " + MAX_FAILED_ATTEMPTS + " failed attempts. Contact the Manager."
            );
        }
        int remaining = MAX_FAILED_ATTEMPTS - nextAttempts;
        throw new AuthenticationException("Invalid credentials. Attempts remaining: " + remaining);
    }

    private void resetFailedAttemptsIfNeeded(User user) {
        if (user.getFailedAttempts() > 0) {
            userRepository.updateFailedAttempts(user.getId(), 0, false);
        }
    }

    private void validatePinFormat(String pin) {
        boolean allDigits = pin.chars().allMatch(Character::isDigit);
        int length = pin.length();
        if (!allDigits || length < MIN_PIN_LENGTH || length > MAX_PIN_LENGTH) {
            throw new ValidationException("Plucker PIN must be 4 to 6 digits.");
        }
    }
}
