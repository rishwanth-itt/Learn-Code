package com.teaworks.model;

import java.time.LocalDate;

public record AuditLogFilter(
        LocalDate fromDate,
        LocalDate toDate,
        String username,
        String pluckerCode
) {
}
