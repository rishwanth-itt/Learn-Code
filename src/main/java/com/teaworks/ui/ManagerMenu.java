package com.teaworks.ui;

import com.teaworks.model.User;
import org.springframework.stereotype.Component;

@Component
public class ManagerMenu {

    private final UserManagementMenu userManagementMenu;
    private final MasterDataMenu masterDataMenu;
    private final ManagerRecheckMenu managerRecheckMenu;
    private final ManagerReportMenu managerReportMenu;
    private final AuditLogMenu auditLogMenu;
    private final SecretChangePrompt secretChangePrompt;

    public ManagerMenu(
            UserManagementMenu userManagementMenu,
            MasterDataMenu masterDataMenu,
            ManagerRecheckMenu managerRecheckMenu,
            ManagerReportMenu managerReportMenu,
            AuditLogMenu auditLogMenu,
            SecretChangePrompt secretChangePrompt
    ) {
        this.userManagementMenu = userManagementMenu;
        this.masterDataMenu = masterDataMenu;
        this.managerRecheckMenu = managerRecheckMenu;
        this.managerReportMenu = managerReportMenu;
        this.auditLogMenu = auditLogMenu;
        this.secretChangePrompt = secretChangePrompt;
    }

    public void show(User manager, ConsoleReader reader) {
        boolean running = true;
        while (running) {
            printHeader(manager);
            int choice = reader.readInt("Enter choice: ");
            running = handleChoice(choice, manager, reader);
        }
    }

    private void printHeader(User manager) {
        System.out.println("\n------- MANAGER MENU (" + manager.getFullName() + ") -------");
        System.out.println("1. Manage Users (List / Create / Unlock / Status)");
        System.out.println("2. Master Data (Fields, Rates, Advances)");
        System.out.println("3. Wage Rule Order");
        System.out.println("4. Re-check Requests");
        System.out.println("5. Reports");
        System.out.println("6. Audit Log");
        System.out.println("7. Change Own Password");
        System.out.println("8. Logout");
    }

    private boolean handleChoice(int choice, User manager, ConsoleReader reader) {
        switch (choice) {
            case 1 -> userManagementMenu.show(manager, reader);
            case 2 -> masterDataMenu.show(reader);
            case 3 -> masterDataMenu.manageWageRuleOrder(reader);
            case 4 -> managerRecheckMenu.show(manager, reader);
            case 5 -> managerReportMenu.show(reader);
            case 6 -> auditLogMenu.show(reader);
            case 7 -> secretChangePrompt.run(manager, reader);
            case 8 -> {
                System.out.println("Logged out.");
                return false;
            }
            default -> System.out.println("Invalid choice. Try again.");
        }
        return true;
    }
}
