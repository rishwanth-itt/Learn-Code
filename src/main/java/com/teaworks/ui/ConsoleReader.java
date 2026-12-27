package com.teaworks.ui;

import java.time.LocalDate;
import java.util.Scanner;

public final class ConsoleReader {

    private final Scanner scanner = new Scanner(System.in);

    public String readLine(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    public int readInt(String prompt) {
        while (true) {
            String raw = readLine(prompt);
            try {
                return Integer.parseInt(raw);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    public LocalDate readDateOrToday(String prompt) {
        String raw = readLine(prompt);
        return raw.isBlank() ? LocalDate.now() : LocalDate.parse(raw);
    }
}
