package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Field(
        long id,
        String fieldCode,
        String division,
        BigDecimal areaHectares,
        YieldCategory yieldCategory,
        int pluckingCycleDays,
        LocalDate lastPluckedDate,
        boolean active
) {
}
