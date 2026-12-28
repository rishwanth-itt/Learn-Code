package com.teaworks.ui;

import com.teaworks.model.Role;
import com.teaworks.model.User;
import com.teaworks.service.AuthService;
import org.springframework.stereotype.Component;

@Component
public class SecretChangePrompt {

    private final AuthService authService;

    public SecretChangePrompt(AuthService authService) {
        this.authService = authService;
    }

    public void run(User user, ConsoleReader reader) {
        String label = user.getRole() == Role.PLUCKER ? "PIN" : "password";
        String requirement = user.getRole() == Role.PLUCKER ? " (4-6 digits)" : "";
        try {
            String current = reader.readLine("Current " + label + ": ");
            String updated = reader.readLine("New " + label + requirement + ": ");
            authService.changeSecret(user, current, updated);
            System.out.println("Updated " + label + " successfully.");
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }
}
