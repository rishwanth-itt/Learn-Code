package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RateCardRequest(
        SeasonType seasonType,
        BigDecimal dailyTargetKg,
        BigDecimal baseRatePerDay,
        BigDecimal incentivePerKg,
        BigDecimal seasonBonusPct,
        LocalDate validFrom
) {
}
