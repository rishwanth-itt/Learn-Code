package com.teaworks.ui;

import com.teaworks.model.DateRange;
import com.teaworks.model.FieldYieldReportRow;
import com.teaworks.model.PluckerPerformanceRow;
import com.teaworks.model.RotationFairnessRow;
import com.teaworks.service.ReportService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Component
public class ManagerReportMenu {

    private final ReportService reportService;
    private final DueFieldPrinter dueFieldPrinter;

    public ManagerReportMenu(ReportService reportService, DueFieldPrinter dueFieldPrinter) {
        this.reportService = reportService;
        this.dueFieldPrinter = dueFieldPrinter;
    }

    public void show(ConsoleReader reader) {
        System.out.println("\n--- MANAGER REPORTS ---");
        System.out.println("1. Field Yield, Made Tea & Falling Yield");
        System.out.println("2. Overdue & Due Fields");
        System.out.println("3. Plucker Performance, Target Misses & Attendance");
        System.out.println("4. Rotation Fairness (HIGH vs MEDIUM vs LOW)");
        System.out.println("5. Back");
        int choice = reader.readInt("Enter choice: ");
        handleChoice(choice, reader);
    }

    private void handleChoice(int choice, ConsoleReader reader) {
        try {
            switch (choice) {
                case 1 -> showFieldYield(reader);
                case 2 -> showOverdueFields(reader);
                case 3 -> showPluckerPerformance(reader);
                case 4 -> showRotationFairness(reader);
                case 5 -> { }
                default -> System.out.println("Invalid choice.");
            }
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private void showFieldYield(ConsoleReader reader) {
        String raw = reader.readLine("Month (yyyy-MM, blank for current month): ");
        YearMonth month = raw.isBlank() ? YearMonth.now() : YearMonth.parse(raw);
        List<FieldYieldReportRow> rows = reportService.getFieldYieldReport(month);
        System.out.printf("%-6s %-8s %-7s %-9s %-9s %-9s %-9s %-8s%n",
                "Field", "Yield", "Area", "Cur(kg)", "Prev(kg)", "kg/ha", "MadeTea", "Trend");
        for (FieldYieldReportRow r : rows) {
            System.out.printf("%-6s %-8s %-7s %-9s %-9s %-9s %-9s %-8s%n",
                    r.fieldCode(), r.yieldCategory(), r.areaHectares(),
                    r.currentNetKg(), r.previousMonthNetKg(), r.kgPerHectare(),
                    r.madeTeaKg(), r.fallingYield() ? "FALLING" : "OK");
        }
    }

    private void showOverdueFields(ConsoleReader reader) {
        LocalDate asOf = reader.readDateOrToday("As of date (yyyy-MM-dd, blank for today): ");
        dueFieldPrinter.print(reportService.getOverdueFields(asOf));
    }

    private void showPluckerPerformance(ConsoleReader reader) {
        DateRange range = readDateRange(reader);
        List<PluckerPerformanceRow> rows = reportService.getPluckerPerformanceReport(range);
        System.out.printf("%-8s %-16s %-6s %-9s %-4s %-4s %-4s %-4s %-6s%n",
                "Plucker", "Name", "Group", "NetKg", "P", "HD", "A", "L", "Misses");
        for (PluckerPerformanceRow r : rows) {
            System.out.printf("%-8s %-16s %-6s %-9s %-4d %-4d %-4d %-4d %-6d%n",
                    r.pluckerCode(), r.fullName(), r.groupCode(), r.totalNetKg(),
                    r.presentDays(), r.halfDays(), r.absentDays(), r.leaveDays(), r.targetMisses());
        }
    }

    private void showRotationFairness(ConsoleReader reader) {
        DateRange range = readDateRange(reader);
        List<RotationFairnessRow> rows = reportService.getRotationFairnessReport(range);
        System.out.printf("%-8s %-16s %-6s %-6s %-6s %-6s%n",
                "Plucker", "Name", "Group", "HIGH", "MED", "LOW");
        for (RotationFairnessRow r : rows) {
            System.out.printf("%-8s %-16s %-6s %-6d %-6d %-6d%n",
                    r.pluckerCode(), r.fullName(), r.groupCode(),
                    r.highCount(), r.mediumCount(), r.lowCount());
        }
    }

    private DateRange readDateRange(ConsoleReader reader) {
        LocalDate from = LocalDate.parse(reader.readLine("From date (yyyy-MM-dd): "));
        LocalDate to = LocalDate.parse(reader.readLine("To date (yyyy-MM-dd): "));
        return new DateRange(from, to);
    }
}
