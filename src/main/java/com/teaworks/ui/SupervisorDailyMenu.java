package com.teaworks.ui;

import com.teaworks.model.AssignFieldRequest;
import com.teaworks.model.AttendanceRecord;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.DueField;
import com.teaworks.model.OpenWorkDayRequest;
import com.teaworks.model.RollCallExceptionRequest;
import com.teaworks.model.User;
import com.teaworks.model.WorkDay;
import com.teaworks.service.FieldAssignmentService;
import com.teaworks.service.RollCallService;
import com.teaworks.service.WorkDayService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Component
public class SupervisorDailyMenu {

    private final WorkDayService workDayService;
    private final RollCallService rollCallService;
    private final FieldAssignmentService fieldAssignmentService;

    public SupervisorDailyMenu(
            WorkDayService workDayService,
            RollCallService rollCallService,
            FieldAssignmentService fieldAssignmentService
    ) {
        this.workDayService = workDayService;
        this.rollCallService = rollCallService;
        this.fieldAssignmentService = fieldAssignmentService;
    }

    public void openWorkDayAndRollCall(User supervisor, ConsoleReader reader) {
        try {
            LocalDate date = readDateOrToday(reader);
            openWorkDayIfNeeded(date, supervisor, reader);
            takeGroupRollCall(date, supervisor, reader);
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    public void assignField(User supervisor, ConsoleReader reader) {
        try {
            LocalDate date = readDateOrToday(reader);
            printDueFields(fieldAssignmentService.listDueFields(date));
            String groupCode = reader.readLine("Group code (e.g. G1): ");
            String fieldCode = reader.readLine("Field code to assign (e.g. F07): ");
            int count = fieldAssignmentService.assignGroupToField(
                    new AssignFieldRequest(date, groupCode, fieldCode, supervisor.getId())
            );
            System.out.println("Assigned " + count + " present pluckers from "
                    + groupCode.toUpperCase() + " to " + fieldCode.toUpperCase() + ".");
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    public void closeDay(User supervisor, ConsoleReader reader) {
        try {
            LocalDate date = readDateOrToday(reader);
            String division = reader.readLine("Division (e.g. North): ");
            workDayService.closeWorkDay(date, division, supervisor.getId());
            System.out.println("Work day closed for " + division + " on " + date + ".");
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private LocalDate readDateOrToday(ConsoleReader reader) {
        String raw = reader.readLine("Work date (yyyy-MM-dd, blank for today): ");
        return raw.isBlank() ? LocalDate.now() : LocalDate.parse(raw);
    }

    private void openWorkDayIfNeeded(LocalDate date, User supervisor, ConsoleReader reader) {
        String openChoice = reader.readLine("Open a new work day first? (Y/N): ");
        if (!openChoice.equalsIgnoreCase("Y")) {
            return;
        }
        String division = reader.readLine("Division (e.g. North): ");
        BigDecimal defaultWet = workDayService.getDefaultWetLeafPct();
        int defaultRounds = workDayService.getDefaultTotalRounds();
        String wetInput = reader.readLine("Wet-leaf % (blank for default " + defaultWet + "): ");
        String roundsInput = reader.readLine("Total rounds (blank for default " + defaultRounds + "): ");
        BigDecimal wetPct = wetInput.isBlank() ? defaultWet : new BigDecimal(wetInput);
        int rounds = roundsInput.isBlank() ? defaultRounds : Integer.parseInt(roundsInput);
        WorkDay day = workDayService.openWorkDay(
                new OpenWorkDayRequest(date, division, wetPct, rounds, supervisor.getId())
        );
        System.out.println("Opened work day: " + day.workDate() + " | Wet-leaf: "
                + day.wetLeafPct() + "% | Rounds: " + day.totalRounds());
    }

    private void takeGroupRollCall(LocalDate date, User supervisor, ConsoleReader reader) {
        String groupCode = reader.readLine("Group code for roll call (e.g. G1): ");
        List<AttendanceRecord> records = rollCallService.startGroupRollCall(date, groupCode, supervisor.getId());
        printRollCall(records);
        while (true) {
            String pluckerCode = reader.readLine("Mark exception Plucker ID (or blank when done): ");
            if (pluckerCode.isBlank()) {
                return;
            }
            AttendanceStatus status = AttendanceStatus.valueOf(
                    reader.readLine("Status (ABSENT / HALF_DAY / LEAVE / PRESENT): ").toUpperCase()
            );
            rollCallService.markException(
                    new RollCallExceptionRequest(date, pluckerCode, status, supervisor.getId())
            );
            printRollCall(rollCallService.getGroupRollCall(date, groupCode));
        }
    }

    private void printRollCall(List<AttendanceRecord> records) {
        System.out.printf("%-10s %-20s %-10s%n", "Plucker", "Name", "Status");
        for (AttendanceRecord r : records) {
            System.out.printf("%-10s %-20s %-10s%n", r.pluckerCode(), r.fullName(), r.status());
        }
    }

    private void printDueFields(List<DueField> dueFields) {
        System.out.println("\n--- FIELDS DUE (OVERDUE FIRST) ---");
        if (dueFields.isEmpty()) {
            System.out.println("No fields are due or overdue on this date.");
            return;
        }
        System.out.printf("%-8s %-8s %-8s %-18s%n", "Field", "Yield", "Area", "Status");
        for (DueField df : dueFields) {
            String status = df.isOverdue()
                    ? "OVERDUE (" + df.overdueDays() + " days)"
                    : "DUE TODAY";
            System.out.printf("%-8s %-8s %-8s %-18s%n",
                    df.field().fieldCode(), df.field().yieldCategory(), df.field().areaHectares(), status);
        }
    }
}
