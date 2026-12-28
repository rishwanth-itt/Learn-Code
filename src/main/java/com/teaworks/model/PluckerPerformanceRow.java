package com.teaworks.model;

import java.math.BigDecimal;

public record PluckerPerformanceRow(
        String pluckerCode,
        String fullName,
        String groupCode,
        BigDecimal totalNetKg,
        int presentDays,
        int halfDays,
        int absentDays,
        int leaveDays,
        int targetMisses
) {
}
