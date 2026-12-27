package com.teaworks.model;

import java.math.BigDecimal;

public record NetWeightBreakdown(
        BigDecimal grossKg,
        BigDecimal tareKg,
        BigDecimal leafKg,
        BigDecimal wetLeafPct,
        BigDecimal wetLeafKg,
        BigDecimal rejectedKg,
        BigDecimal netKg
) {
}
