package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record WageRunInput(
        LocalDate weekStart,
        LocalDate weekEnd,
        BigDecimal minWagePerDay,
        List<String> orderedRules,
        long clerkId
) {
}
