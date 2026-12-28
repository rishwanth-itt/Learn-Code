package com.teaworks.ui;

import com.teaworks.model.ClerkDashboard;
import com.teaworks.model.User;
import com.teaworks.service.DashboardService;
import org.springframework.stereotype.Component;

@Component
public class ClerkMenu {

    private final DashboardService dashboardService;
    private final ClerkWageMenu clerkWageMenu;
    private final ClerkWeighmentMenu clerkWeighmentMenu;
    private final ClerkRecheckMenu clerkRecheckMenu;
    private final SecretChangePrompt secretChangePrompt;

    public ClerkMenu(
            DashboardService dashboardService,
            ClerkWageMenu clerkWageMenu,
            ClerkWeighmentMenu clerkWeighmentMenu,
            ClerkRecheckMenu clerkRecheckMenu,
            SecretChangePrompt secretChangePrompt
    ) {
        this.dashboardService = dashboardService;
        this.clerkWageMenu = clerkWageMenu;
        this.clerkWeighmentMenu = clerkWeighmentMenu;
        this.clerkRecheckMenu = clerkRecheckMenu;
        this.secretChangePrompt = secretChangePrompt;
    }

    public void show(User clerk, ConsoleReader reader) {
        boolean running = true;
        while (running) {
            ClerkDashboard d = dashboardService.getClerkDashboard();
            System.out.println("\n------- PAYROLL CLERK MENU (" + clerk.getFullName() + ") -------");
            System.out.printf("Closed days awaiting wage run: %d | Draft slips awaiting review: %d%n",
                    d.closedDaysPendingRun(), d.draftSlipsAwaitingReview());
            System.out.println("1. Run Weekly Wages");
            System.out.println("2. Review / Finalise Draft Slips");
            System.out.println("3. Correct Closed-Day Weighment");
            System.out.println("4. Process Approved Re-checks");
            System.out.println("5. Export Wage Slips (TXT / CSV)");
            System.out.println("6. Change Own Password");
            System.out.println("7. Logout");
            int choice = reader.readInt("Enter choice: ");
            running = handleChoice(choice, clerk, reader);
        }
    }

    private boolean handleChoice(int choice, User clerk, ConsoleReader reader) {
        switch (choice) {
            case 1 -> clerkWageMenu.runWeeklyWages(clerk, reader);
            case 2 -> clerkWageMenu.reviewAndFinalise(clerk, reader);
            case 3 -> clerkWeighmentMenu.correctClosedDayWeighment(clerk, reader);
            case 4 -> clerkRecheckMenu.processApprovedRechecks(clerk, reader);
            case 5 -> clerkWageMenu.exportSlips(reader);
            case 6 -> secretChangePrompt.run(clerk, reader);
            case 7 -> {
                System.out.println("Logged out.");
                return false;
            }
            default -> System.out.println("Invalid choice. Try again.");
        }
        return true;
    }
}
