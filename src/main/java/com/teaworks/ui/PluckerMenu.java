package com.teaworks.ui;

import com.teaworks.model.User;
import org.springframework.stereotype.Component;

@Component
public class PluckerMenu {

    private final SecretChangePrompt secretChangePrompt;

    public PluckerMenu(SecretChangePrompt secretChangePrompt) {
        this.secretChangePrompt = secretChangePrompt;
    }

    public void show(User plucker, ConsoleReader reader) {
        boolean running = true;
        while (running) {
            System.out.println("\n------- MY RECORDS (" + plucker.getUsername() + " - " + plucker.getFullName() + ") -------");
            System.out.println("1. My Attendance & Assignments [Day 7]");
            System.out.println("2. My Weighments [Day 7]");
            System.out.println("3. My Wage Slips [Day 7]");
            System.out.println("4. Raise Re-check Request [Day 7]");
            System.out.println("5. Change PIN");
            System.out.println("6. Logout");
            int choice = reader.readInt("Enter choice: ");
            running = handleChoice(choice, plucker, reader);
        }
    }

    private boolean handleChoice(int choice, User plucker, ConsoleReader reader) {
        switch (choice) {
            case 1, 2, 3, 4 -> System.out.println("This module will be enabled in the upcoming days.");
            case 5 -> secretChangePrompt.run(plucker, reader);
            case 6 -> {
                System.out.println("Logged out.");
                return false;
            }
            default -> System.out.println("Invalid choice. Try again.");
        }
        return true;
    }
}
