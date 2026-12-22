package com.teaworks.model;

public final class PluckerUser extends User {

    public PluckerUser(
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
        return Role.PLUCKER;
    }
}
