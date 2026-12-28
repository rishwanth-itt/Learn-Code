package com.teaworks.util;

import com.teaworks.model.Field;
import com.teaworks.model.FieldYieldInput;
import com.teaworks.model.FieldYieldReportRow;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class FieldYieldCalculator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int SCALE = 2;

    private FieldYieldCalculator() {
    }

    public static FieldYieldReportRow buildRow(FieldYieldInput input) {
        Field field = input.field();
        BigDecimal scaledCurrent = scale(input.currentNetKg());
        BigDecimal scaledPrevious = scale(input.previousMonthNetKg());
        BigDecimal kgPerHa = scaledCurrent.divide(field.areaHectares(), SCALE, RoundingMode.HALF_UP);
        BigDecimal madeTea = scale(
                scaledCurrent.multiply(input.madeTeaPct()).divide(ONE_HUNDRED, SCALE, RoundingMode.HALF_UP)
        );
        boolean falling = scaledPrevious.compareTo(BigDecimal.ZERO) > 0
                && scaledCurrent.compareTo(scaledPrevious) < 0;
        return new FieldYieldReportRow(
                field.fieldCode(), field.division(), field.yieldCategory(), field.areaHectares(),
                scaledCurrent, scaledPrevious, kgPerHa, madeTea, falling
        );
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
