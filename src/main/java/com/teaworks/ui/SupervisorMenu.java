package com.teaworks.ui;

import com.teaworks.model.SupervisorDashboard;
import com.teaworks.model.User;
import com.teaworks.service.DashboardService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class SupervisorMenu {

    private final DashboardService dashboardService;
    private final SupervisorDailyMenu supervisorDailyMenu;
    private final SupervisorWeighmentMenu supervisorWeighmentMenu;
    private final SecretChangePrompt secretChangePrompt;

    public SupervisorMenu(
            DashboardService dashboardService,
            SupervisorDailyMenu supervisorDailyMenu,
            SupervisorWeighmentMenu supervisorWeighmentMenu,
            SecretChangePrompt secretChangePrompt
    ) {
        this.dashboardService = dashboardService;
        this.supervisorDailyMenu = supervisorDailyMenu;
        this.supervisorWeighmentMenu = supervisorWeighmentMenu;
        this.secretChangePrompt = secretChangePrompt;
    }

    public void show(User supervisor, ConsoleReader reader) {
        boolean running = true;
        while (running) {
            SupervisorDashboard d = dashboardService.getSupervisorDashboard(LocalDate.now());
            System.out.println("\n------- SUPERVISOR MENU (" + supervisor.getFullName() + ") -------");
            System.out.printf("Date: %s | Present: %d | Leaf today: %s kg | Fields due: %d%n",
                    d.today(), d.pluckersPresent(), d.kgSoFar(), d.fieldsDue());
            System.out.println("1. Open Work Day & Roll Call");
            System.out.println("2. Assign Fields");
            System.out.println("3. Enter Weighment");
            System.out.println("4. Correct Same-Day Weighment");
            System.out.println("5. Close Day");
            System.out.println("6. Change Own Password");
            System.out.println("7. Logout");
            int choice = reader.readInt("Enter choice: ");
            running = handleChoice(choice, supervisor, reader);
        }
    }

    private boolean handleChoice(int choice, User supervisor, ConsoleReader reader) {
        switch (choice) {
            case 1 -> supervisorDailyMenu.openWorkDayAndRollCall(supervisor, reader);
            case 2 -> supervisorDailyMenu.assignField(supervisor, reader);
            case 3 -> supervisorWeighmentMenu.enterWeighment(supervisor, reader);
            case 4 -> supervisorWeighmentMenu.correctSameDayWeighment(supervisor, reader);
            case 5 -> supervisorDailyMenu.closeDay(supervisor, reader);
            case 6 -> secretChangePrompt.run(supervisor, reader);
            case 7 -> {
                System.out.println("Logged out.");
                return false;
            }
            default -> System.out.println("Invalid choice. Try again.");
        }
        return true;
    }
}
