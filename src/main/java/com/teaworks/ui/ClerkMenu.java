package com.teaworks.ui;

import com.teaworks.model.User;
import org.springframework.stereotype.Component;

@Component
public class ClerkMenu {

    private final SecretChangePrompt secretChangePrompt;

    public ClerkMenu(SecretChangePrompt secretChangePrompt) {
        this.secretChangePrompt = secretChangePrompt;
    }

    public void show(User clerk, ConsoleReader reader) {
        boolean running = true;
        while (running) {
            System.out.println("\n------- PAYROLL CLERK MENU (" + clerk.getFullName() + ") -------");
            System.out.println("1. Run Weekly Wages [Day 6]");
            System.out.println("2. Review / Finalise Draft Slips [Day 6]");
            System.out.println("3. Correct Closed-Day Weighment [Day 5]");
            System.out.println("4. Export Wage Slips (TXT / CSV) [Day 6]");
            System.out.println("5. Change Own Password");
            System.out.println("6. Logout");
            int choice = reader.readInt("Enter choice: ");
            running = handleChoice(choice, clerk, reader);
        }
    }

    private boolean handleChoice(int choice, User clerk, ConsoleReader reader) {
        switch (choice) {
            case 1, 2, 3, 4 -> System.out.println("This module will be enabled in the upcoming days.");
            case 5 -> secretChangePrompt.run(clerk, reader);
            case 6 -> {
                System.out.println("Logged out.");
                return false;
            }
            default -> System.out.println("Invalid choice. Try again.");
        }
        return true;
    }
}
