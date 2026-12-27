package com.teaworks.model;

import java.math.BigDecimal;

public record WeighmentSummary(
        long weighmentId,
        String pluckerCode,
        BigDecimal grossKg,
        BigDecimal tareKg,
        BigDecimal leafKg,
        BigDecimal wetLeafPct,
        BigDecimal wetLeafKg,
        BigDecimal rejectedKg,
        BigDecimal netKg,
        BigDecimal dailyTotalKg,
        BigDecimal dailyTargetKg
) {
}
