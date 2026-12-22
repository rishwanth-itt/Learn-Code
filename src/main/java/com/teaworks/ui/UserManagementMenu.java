package com.teaworks.ui;

import com.teaworks.model.Role;
import com.teaworks.model.User;
import com.teaworks.service.UserService;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UserManagementMenu {

    private final UserService userService;

    public UserManagementMenu(UserService userService) {
        this.userService = userService;
    }

    public void show(User manager, ConsoleReader reader) {
        System.out.println("\n--- USER MANAGEMENT ---");
        System.out.println("1. List all users");
        System.out.println("2. Create user");
        System.out.println("3. Unlock locked account");
        System.out.println("4. Activate / Deactivate user");
        System.out.println("5. Back");
        int choice = reader.readInt("Enter choice: ");
        handleChoice(choice, manager, reader);
    }

    private void handleChoice(int choice, User manager, ConsoleReader reader) {
        try {
            switch (choice) {
                case 1 -> printUsers(userService.listAllUsers());
                case 2 -> createUser(manager, reader);
                case 3 -> unlockUser(manager, reader);
                case 4 -> toggleActive(manager, reader);
                case 5 -> { }
                default -> System.out.println("Invalid choice.");
            }
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void printUsers(List<User> users) {
        System.out.printf("%-14s %-20s %-12s %-8s %-8s%n", "Username", "Name", "Role", "Locked", "Active");
        for (User u : users) {
            System.out.printf("%-14s %-20s %-12s %-8s %-8s%n",
                    u.getUsername(), u.getFullName(), u.getRole(), u.isLocked(), u.isActive());
        }
    }

    private void createUser(User manager, ConsoleReader reader) {
        String username = reader.readLine("Username (or Plucker ID): ");
        String fullName = reader.readLine("Full name: ");
        Role role = Role.valueOf(reader.readLine("Role (MANAGER/SUPERVISOR/CLERK/PLUCKER): ").toUpperCase());
        String secret = reader.readLine(role == Role.PLUCKER ? "PIN (4-6 digits): " : "Password: ");
        userService.createUser(username, fullName, role, secret, manager.getId());
        System.out.println("User created: " + username);
    }

    private void unlockUser(User manager, ConsoleReader reader) {
        String username = reader.readLine("Username to unlock: ");
        userService.unlockUser(username, manager.getId());
        System.out.println("Account unlocked: " + username);
    }

    private void toggleActive(User manager, ConsoleReader reader) {
        String username = reader.readLine("Username: ");
        boolean active = reader.readLine("Set active? (Y/N): ").equalsIgnoreCase("Y");
        userService.setUserActive(username, active, manager.getId());
        System.out.println("Updated active=" + active + " for " + username);
    }
}
