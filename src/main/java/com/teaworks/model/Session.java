package com.teaworks.model;

public final class Session {

    private final User currentUser;

    public Session(User currentUser) {
        this.currentUser = currentUser;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public Role getRole() {
        return currentUser.getRole();
    }
}
