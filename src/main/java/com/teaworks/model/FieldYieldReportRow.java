package com.teaworks.model;

import java.math.BigDecimal;

public record FieldYieldReportRow(
        String fieldCode,
        String division,
        YieldCategory yieldCategory,
        BigDecimal areaHectares,
        BigDecimal currentNetKg,
        BigDecimal previousMonthNetKg,
        BigDecimal kgPerHectare,
        BigDecimal madeTeaKg,
        boolean fallingYield
) {
}
