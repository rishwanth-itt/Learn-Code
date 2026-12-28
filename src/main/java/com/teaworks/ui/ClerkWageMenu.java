package com.teaworks.ui;

import com.teaworks.model.User;
import com.teaworks.model.WageSlip;
import com.teaworks.service.WageFinalisationService;
import com.teaworks.service.WageRunService;
import com.teaworks.util.WageSlipExporter;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

@Component
public class ClerkWageMenu {

    private final WageRunService wageRunService;
    private final WageFinalisationService finalisationService;
    private final WageSlipExporter slipExporter;

    public ClerkWageMenu(
            WageRunService wageRunService,
            WageFinalisationService finalisationService,
            WageSlipExporter slipExporter
    ) {
        this.wageRunService = wageRunService;
        this.finalisationService = finalisationService;
        this.slipExporter = slipExporter;
    }

    public void runWeeklyWages(User clerk, ConsoleReader reader) {
        try {
            LocalDate weekStart = LocalDate.parse(reader.readLine("Week start date (yyyy-MM-dd, Monday): "));
            List<WageSlip> slips = wageRunService.runWeeklyWages(weekStart, clerk.getId());
            System.out.println("Draft wage slips generated: " + slips.size());
            printSlipSummaryTable(slips);
        } catch (RuntimeException ex) {
            System.out.println(ex.getMessage());
            System.out.println("Wage run cancelled. No slips were saved.");
        }
    }

    public void reviewAndFinalise(User clerk, ConsoleReader reader) {
        try {
            LocalDate weekStart = LocalDate.parse(reader.readLine("Week start date (yyyy-MM-dd): "));
            List<WageSlip> slips = wageRunService.listWeekSlips(weekStart);
            if (slips.isEmpty()) {
                System.out.println("No wage slips found for " + weekStart);
                return;
            }
            printSlipSummaryTable(slips);
            handleReviewActions(slips, clerk, reader);
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    public void exportSlips(ConsoleReader reader) {
        try {
            LocalDate weekStart = LocalDate.parse(reader.readLine("Week start date (yyyy-MM-dd): "));
            List<WageSlip> slips = wageRunService.listWeekSlips(weekStart);
            if (slips.isEmpty()) {
                System.out.println("No wage slips found for " + weekStart);
                return;
            }
            Path txtPath = slipExporter.exportTxt(weekStart, slips);
            Path csvPath = slipExporter.exportCsv(weekStart, slips);
            System.out.println("Exported TXT: " + txtPath);
            System.out.println("Exported CSV: " + csvPath);
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void handleReviewActions(List<WageSlip> slips, User clerk, ConsoleReader reader) {
        LocalDate weekStart = slips.getFirst().weekStart();
        System.out.println("\n1. View detailed slip  2. Recalculate plucker draft  3. Finalise & lock all  4. Back");
        int choice = reader.readInt("Enter choice: ");
        switch (choice) {
            case 1 -> viewSingleSlip(slips, reader);
            case 2 -> recalculateOne(weekStart, clerk, reader);
            case 3 -> finaliseAll(weekStart, clerk);
            case 4 -> { }
            default -> System.out.println("Invalid choice.");
        }
    }

    private void viewSingleSlip(List<WageSlip> slips, ConsoleReader reader) {
        String code = reader.readLine("Plucker ID: ").toUpperCase();
        slips.stream()
                .filter(s -> s.pluckerCode().equalsIgnoreCase(code))
                .findFirst()
                .ifPresentOrElse(
                        slip -> System.out.println("\n" + slipExporter.formatSlipText(slip)),
                        () -> System.out.println("Slip not found for " + code)
                );
    }

    private void recalculateOne(LocalDate weekStart, User clerk, ConsoleReader reader) {
        String code = reader.readLine("Plucker ID to recalculate: ");
        WageSlip updated = wageRunService.recalculateDraftSlip(weekStart, code, clerk.getId());
        System.out.println("\n" + slipExporter.formatSlipText(updated));
    }

    private void finaliseAll(LocalDate weekStart, User clerk) {
        int count = finalisationService.finaliseWeek(weekStart, clerk.getId());
        System.out.println("Finalised and locked " + count + " wage slips for week starting " + weekStart + ".");
    }

    private void printSlipSummaryTable(List<WageSlip> slips) {
        System.out.printf("%-10s %-18s %-6s %-10s %-10s %-10s%n",
                "Plucker", "Name", "Days", "NetKg", "NetPay", "Status");
        for (WageSlip s : slips) {
            System.out.printf("%-10s %-18s %-6s %-10s %-10s %-10s%n",
                    s.pluckerCode(), s.pluckerName(), s.daysPresent(), s.totalNetKg(), s.netPayable(), s.status());
        }
    }
}
