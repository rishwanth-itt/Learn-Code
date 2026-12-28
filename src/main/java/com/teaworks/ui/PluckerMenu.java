package com.teaworks.ui;

import com.teaworks.model.PluckerAttendanceView;
import com.teaworks.model.PluckerDashboard;
import com.teaworks.model.PluckerWeighmentView;
import com.teaworks.model.RaiseRecheckInput;
import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.User;
import com.teaworks.model.WageSlip;
import com.teaworks.service.DashboardService;
import com.teaworks.service.PluckerSelfService;
import com.teaworks.service.RecheckService;
import com.teaworks.util.WageSlipExporter;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class PluckerMenu {

    private final DashboardService dashboardService;
    private final PluckerSelfService selfService;
    private final RecheckService recheckService;
    private final WageSlipExporter slipExporter;
    private final SecretChangePrompt secretChangePrompt;

    public PluckerMenu(
            DashboardService dashboardService,
            PluckerSelfService selfService,
            RecheckService recheckService,
            WageSlipExporter slipExporter,
            SecretChangePrompt secretChangePrompt
    ) {
        this.dashboardService = dashboardService;
        this.selfService = selfService;
        this.recheckService = recheckService;
        this.slipExporter = slipExporter;
        this.secretChangePrompt = secretChangePrompt;
    }

    public void show(User plucker, ConsoleReader reader) {
        boolean running = true;
        while (running) {
            printDashboardHeader(plucker);
            System.out.println("1. My Attendance & Assignments");
            System.out.println("2. My Weighments");
            System.out.println("3. My Wage Slips");
            System.out.println("4. Raise Re-check Request (and View Status)");
            System.out.println("5. Change PIN");
            System.out.println("6. Logout");
            int choice = reader.readInt("Enter choice: ");
            running = handleChoice(choice, plucker, reader);
        }
    }

    private void printDashboardHeader(User plucker) {
        System.out.println("\n------- MY RECORDS (" + plucker.getUsername() + " - " + plucker.getFullName() + ") -------");
        dashboardService.findPluckerDashboard(plucker.getId(), LocalDate.now())
                .ifPresent(this::printDashboardSummary);
    }

    private void printDashboardSummary(PluckerDashboard d) {
        String lastSlip = d.lastSlipAmount().map(amt -> "Rs " + amt).orElse("None yet");
        System.out.printf("Today: %s kg / %s kg target | Last slip: %s%n",
                d.todayNetKg(), d.todayTargetKg(), lastSlip);
    }

    private boolean handleChoice(int choice, User plucker, ConsoleReader reader) {
        switch (choice) {
            case 1 -> showAttendance(plucker);
            case 2 -> showWeighments(plucker);
            case 3 -> showWageSlips(plucker);
            case 4 -> manageRechecks(plucker, reader);
            case 5 -> secretChangePrompt.run(plucker, reader);
            case 6 -> {
                System.out.println("Logged out.");
                return false;
            }
            default -> System.out.println("Invalid choice. Try again.");
        }
        return true;
    }

    private void showAttendance(User plucker) {
        try {
            List<PluckerAttendanceView> list = selfService.getMyAttendance(plucker.getId());
            if (list.isEmpty()) {
                System.out.println("No attendance records yet.");
                return;
            }
            System.out.printf("%-12s %-12s %-10s%n", "Date", "Status", "Field");
            for (PluckerAttendanceView a : list) {
                System.out.printf("%-12s %-12s %-10s%n",
                        a.workDate(), a.status(), a.assignedFieldCode() == null ? "-" : a.assignedFieldCode());
            }
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void showWeighments(User plucker) {
        try {
            List<PluckerWeighmentView> list = selfService.getMyWeighments(plucker.getId());
            if (list.isEmpty()) {
                System.out.println("No weighments recorded yet.");
                return;
            }
            System.out.printf("%-5s %-12s %-6s %-6s %-7s %-7s %-7s %-7s %-7s%n",
                    "ID", "Date", "Round", "Field", "Gross", "Tare", "Wet", "Rej", "Net");
            for (PluckerWeighmentView w : list) {
                System.out.printf("%-5d %-12s %-6d %-6s %-7s %-7s %-7s %-7s %-7s%n",
                        w.id(), w.workDate(), w.roundNo(), w.fieldCode(),
                        w.grossKg(), w.tareKg(), w.wetLeafKg(), w.rejectedKg(), w.netKg());
            }
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void showWageSlips(User plucker) {
        try {
            List<WageSlip> slips = selfService.getMyWageSlips(plucker.getId());
            if (slips.isEmpty()) {
                System.out.println("No wage slips generated yet.");
                return;
            }
            for (WageSlip slip : slips) {
                System.out.println("\n" + slipExporter.formatSlipText(slip));
            }
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void manageRechecks(User plucker, ConsoleReader reader) {
        try {
            printMyRechecks(selfService.getMyRechecks(plucker.getId()));
            String raiseChoice = reader.readLine("Raise a new re-check? (Y/N): ");
            if (!raiseChoice.equalsIgnoreCase("Y")) {
                return;
            }
            showWeighments(plucker);
            long weighmentId = reader.readInt("Weighment ID: ");
            String reason = reader.readLine("Reason: ");
            String code = recheckService.raiseRecheck(
                    new RaiseRecheckInput(plucker.getId(), weighmentId, reason, LocalDate.now())
            );
            System.out.println("Request " + code + " created. Status: PENDING (sent to Manager)");
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void printMyRechecks(List<RecheckRequestView> rechecks) {
        if (rechecks.isEmpty()) {
            System.out.println("No re-check requests raised yet.");
            return;
        }
        System.out.println("\n--- MY RE-CHECK REQUESTS ---");
        for (RecheckRequestView r : rechecks) {
            System.out.printf("%s | %s | Weighment #%d | %s | Note: %s%n",
                    r.requestCode(), r.workDate(), r.weighmentId(), r.status(),
                    r.reviewNote() == null ? "-" : r.reviewNote());
        }
    }
}
