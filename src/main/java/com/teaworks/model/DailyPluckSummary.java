package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

public record DailyPluckSummary(
        LocalDate workDate,
        AttendanceStatus attendanceStatus,
        BigDecimal netKg,
        Optional<RateCard> rateCard
) {
    public BigDecimal dayFraction() {
        return switch (attendanceStatus) {
            case PRESENT -> BigDecimal.ONE;
            case HALF_DAY -> new BigDecimal("0.5");
            case ABSENT, LEAVE -> BigDecimal.ZERO;
        };
    }
}
