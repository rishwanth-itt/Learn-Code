package com.teaworks.model;

public final class ClerkUser extends User {

    public ClerkUser(
            long id,
            String username,
            String fullName,
            String passwordHash,
            int failedAttempts,
            boolean locked,
            boolean active
    ) {
        super(id, username, fullName, passwordHash, failedAttempts, locked, active);
    }

    @Override
    public Role getRole() {
        return Role.CLERK;
    }
}
