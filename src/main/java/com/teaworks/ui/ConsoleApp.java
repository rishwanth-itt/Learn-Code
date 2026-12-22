package com.teaworks.ui;

import com.teaworks.model.Session;
import com.teaworks.model.User;
import com.teaworks.service.AuthService;
import org.springframework.stereotype.Component;

@Component
public class ConsoleApp {

    private final AuthService authService;
    private final ManagerMenu managerMenu;
    private final SupervisorMenu supervisorMenu;
    private final ClerkMenu clerkMenu;
    private final PluckerMenu pluckerMenu;

    public ConsoleApp(
            AuthService authService,
            ManagerMenu managerMenu,
            SupervisorMenu supervisorMenu,
            ClerkMenu clerkMenu,
            PluckerMenu pluckerMenu
    ) {
        this.authService = authService;
        this.managerMenu = managerMenu;
        this.supervisorMenu = supervisorMenu;
        this.clerkMenu = clerkMenu;
        this.pluckerMenu = pluckerMenu;
    }

    public void start() {
        ConsoleReader reader = new ConsoleReader();
        boolean running = true;
        while (running) {
            System.out.println("\n1. Login");
            System.out.println("2. Exit");
            int choice = reader.readInt("Enter choice: ");
            if (choice == 1) {
                attemptLogin(reader);
            } else if (choice == 2) {
                System.out.println("Goodbye!");
                running = false;
            } else {
                System.out.println("Invalid choice.");
            }
        }
    }

    private void attemptLogin(ConsoleReader reader) {
        String username = reader.readLine("Username / Plucker ID: ");
        String secret = reader.readLine("Password / PIN: ");
        try {
            Session session = authService.login(username, secret);
            User user = session.getCurrentUser();
            System.out.println("Login successful. Welcome, " + user.getFullName() + " (" + user.getRole() + ")");
            openRoleMenu(user, reader);
        } catch (RuntimeException ex) {
            System.out.println("Login failed: " + ex.getMessage());
        }
    }

    private void openRoleMenu(User user, ConsoleReader reader) {
        switch (user.getRole()) {
            case MANAGER -> managerMenu.show(user, reader);
            case SUPERVISOR -> supervisorMenu.show(user, reader);
            case CLERK -> clerkMenu.show(user, reader);
            case PLUCKER -> pluckerMenu.show(user, reader);
        }
    }
}
