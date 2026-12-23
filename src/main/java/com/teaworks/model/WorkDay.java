package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record WorkDay(
        long id,
        LocalDate workDate,
        String division,
        BigDecimal wetLeafPct,
        int totalRounds,
        boolean closed
) {
}
