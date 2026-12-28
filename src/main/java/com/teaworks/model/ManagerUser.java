package com.teaworks.model;

public final class ManagerUser extends User {

    public ManagerUser(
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
        return Role.MANAGER;
    }
}
