package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record WageSlip(
        long id,
        long pluckerId,
        String pluckerCode,
        String pluckerName,
        String groupCode,
        LocalDate weekStart,
        LocalDate weekEnd,
        BigDecimal daysPresent,
        BigDecimal totalNetKg,
        BigDecimal netPayable,
        BigDecimal advanceInstalmentDue,
        BigDecimal advanceRecovered,
        BigDecimal advanceBalanceAfter,
        WageSlipStatus status,
        List<WageSlipLine> lines
) {
}
