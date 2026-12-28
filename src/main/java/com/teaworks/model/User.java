package com.teaworks.model;

public abstract class User {

    private final long id;
    private final String username;
    private final String fullName;
    private final String passwordHash;
    private final int failedAttempts;
    private final boolean locked;
    private final boolean active;

    protected User(
            long id,
            String username,
            String fullName,
            String passwordHash,
            int failedAttempts,
            boolean locked,
            boolean active
    ) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.failedAttempts = failedAttempts;
        this.locked = locked;
        this.active = active;
    }

    public abstract Role getRole();

    public long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public boolean isLocked() {
        return locked;
    }

    public boolean isActive() {
        return active;
    }
}
