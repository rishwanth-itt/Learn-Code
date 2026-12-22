package com.teaworks.service;

import com.teaworks.exception.AuthenticationException;
import com.teaworks.exception.ValidationException;
import com.teaworks.model.ManagerUser;
import com.teaworks.model.PluckerUser;
import com.teaworks.model.Role;
import com.teaworks.model.Session;
import com.teaworks.model.User;
import com.teaworks.repository.UserRepository;
import com.teaworks.util.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, auditService);
    }

    @Test
    void logsInWithValidCredentialsAndResetsFailedAttempts() {
        String hash = PasswordHasher.hash("manager123");
        User manager = new ManagerUser(1L, "manager", "Arjun Nair", hash, 2, false, true);
        when(userRepository.findByUsername("manager")).thenReturn(Optional.of(manager));

        Session session = authService.login("manager", "manager123");

        assertEquals(Role.MANAGER, session.getRole());
        verify(userRepository).updateFailedAttempts(1L, 0, false);
        verify(auditService).recordLogin(1L, "manager");
    }

    @Test
    void locksAccountOnThirdFailedAttempt() {
        String hash = PasswordHasher.hash("manager123");
        User manager = new ManagerUser(1L, "manager", "Arjun Nair", hash, 2, false, true);
        when(userRepository.findByUsername("manager")).thenReturn(Optional.of(manager));

        assertThrows(AuthenticationException.class, () -> authService.login("manager", "wrong"));

        verify(userRepository).updateFailedAttempts(1L, 3, true);
        verify(auditService).recordAccountLock(1L, "manager", 3);
    }

    @Test
    void rejectsLoginWhenAccountIsLocked() {
        String hash = PasswordHasher.hash("manager123");
        User lockedUser = new ManagerUser(1L, "manager", "Arjun Nair", hash, 3, true, true);
        when(userRepository.findByUsername("manager")).thenReturn(Optional.of(lockedUser));

        assertThrows(AuthenticationException.class, () -> authService.login("manager", "manager123"));
        verify(userRepository, never()).updateFailedAttempts(anyLong(), anyInt(), anyBoolean());
    }

    @Test
    void rejectsPluckerPinShorterThanFourDigits() {
        assertThrows(ValidationException.class, () -> authService.validateNewSecretFormat(Role.PLUCKER, "123"));
    }

    @Test
    void rejectsPluckerPinWithNonDigits() {
        assertThrows(ValidationException.class, () -> authService.validateNewSecretFormat(Role.PLUCKER, "12ab"));
    }

    @Test
    void acceptsValidFourToSixDigitPluckerPin() {
        assertDoesNotThrow(() -> authService.validateNewSecretFormat(Role.PLUCKER, "1004"));
        assertDoesNotThrow(() -> authService.validateNewSecretFormat(Role.PLUCKER, "123456"));
    }

    @Test
    void changesPluckerPinWhenCurrentPinMatches() {
        String oldHash = PasswordHasher.hash("1004");
        User plucker = new PluckerUser(4L, "P1004", "Lakshmi M", oldHash, 0, false, true);

        authService.changeSecret(plucker, "1004", "5678");

        verify(userRepository).updatePasswordHash(eq(4L), anyString());
    }
}
