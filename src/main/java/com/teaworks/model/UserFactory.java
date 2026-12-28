package com.teaworks.model;

public final class UserFactory {

    private UserFactory() {
    }

    public static User create(
            Role role,
            long id,
            String username,
            String fullName,
            String passwordHash,
            int failedAttempts,
            boolean locked,
            boolean active
    ) {
        return switch (role) {
            case MANAGER -> new ManagerUser(id, username, fullName, passwordHash, failedAttempts, locked, active);
            case SUPERVISOR -> new SupervisorUser(id, username, fullName, passwordHash, failedAttempts, locked, active);
            case CLERK -> new ClerkUser(id, username, fullName, passwordHash, failedAttempts, locked, active);
            case PLUCKER -> new PluckerUser(id, username, fullName, passwordHash, failedAttempts, locked, active);
        };
    }
}
