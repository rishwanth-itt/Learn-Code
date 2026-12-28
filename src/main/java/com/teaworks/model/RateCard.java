package com.teaworks.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public record RateCard(
        long id,
        SeasonType seasonType,
        BigDecimal dailyTargetKg,
        BigDecimal baseRatePerDay,
        BigDecimal incentivePerKg,
        BigDecimal seasonBonusPct,
        LocalDate validFrom,
        LocalDate validTo
) {
    private static final BigDecimal HALF_DIVISOR = new BigDecimal("2");
    private static final int TARGET_SCALE = 2;

    public BigDecimal effectiveTarget(AttendanceStatus status) {
        if (status == AttendanceStatus.HALF_DAY) {
            return dailyTargetKg.divide(HALF_DIVISOR, TARGET_SCALE, RoundingMode.HALF_UP);
        }
        return dailyTargetKg;
    }
}
