package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OpenWorkDayRequest(
        LocalDate workDate,
        String division,
        BigDecimal wetLeafPct,
        int totalRounds,
        long supervisorId
) {
}
