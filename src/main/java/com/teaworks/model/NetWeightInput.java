package com.teaworks.model;

import java.math.BigDecimal;

public record NetWeightInput(
        BigDecimal grossKg,
        BigDecimal tareKg,
        BigDecimal wetLeafPct,
        BigDecimal rejectedKg
) {
}
