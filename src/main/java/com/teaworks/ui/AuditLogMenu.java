package com.teaworks.ui;

import com.teaworks.model.AuditLogFilter;
import com.teaworks.model.AuditLogView;
import com.teaworks.service.AuditService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class AuditLogMenu {

    private final AuditService auditService;

    public AuditLogMenu(AuditService auditService) {
        this.auditService = auditService;
    }

    public void show(ConsoleReader reader) {
        try {
            System.out.println("\n--- AUDIT LOG SEARCH (leave blank to skip a filter) ---");
            LocalDate from = parseOptionalDate(reader.readLine("From date (yyyy-MM-dd): "));
            LocalDate to = parseOptionalDate(reader.readLine("To date (yyyy-MM-dd): "));
            String username = reader.readLine("Username: ");
            String pluckerCode = reader.readLine("Plucker ID: ");
            List<AuditLogView> entries = auditService.searchAuditLog(
                    new AuditLogFilter(from, to, username, pluckerCode)
            );
            printEntries(entries);
        } catch (RuntimeException ex) {
            System.out.println("Error: " + ex.getMessage());
        }
    }

    private LocalDate parseOptionalDate(String raw) {
        return raw.isBlank() ? null : LocalDate.parse(raw);
    }

    private void printEntries(List<AuditLogView> entries) {
        if (entries.isEmpty()) {
            System.out.println("No audit log entries matched.");
            return;
        }
        for (AuditLogView e : entries) {
            System.out.printf("[%s] %-18s | %s#%s | User: %s | Plucker: %s | %s -> %s | Reason: %s%n",
                    e.createdAt(), e.action(), e.entityName(), e.entityId(),
                    valueOrDash(e.performedByUsername()), valueOrDash(e.pluckerCode()),
                    valueOrDash(e.oldValue()), valueOrDash(e.newValue()), valueOrDash(e.reason()));
        }
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
