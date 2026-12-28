package com.teaworks.model;

import java.math.BigDecimal;

public record AdjustmentDeltaInput(
        BigDecimal dayTotalBeforeKg,
        BigDecimal oldWeighmentNetKg,
        BigDecimal newWeighmentNetKg,
        AttendanceStatus attendanceStatus,
        RateCard rateCard
) {
}
