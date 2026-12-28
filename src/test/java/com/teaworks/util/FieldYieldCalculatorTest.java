package com.teaworks.util;

import com.teaworks.model.Field;
import com.teaworks.model.FieldYieldInput;
import com.teaworks.model.FieldYieldReportRow;
import com.teaworks.model.YieldCategory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldYieldCalculatorTest {

    private static final BigDecimal MADE_TEA_PCT = new BigDecimal("22.00");

    @Test
    void calculatesKgPerHectare() {
        FieldYieldReportRow row = FieldYieldCalculator.buildRow(new FieldYieldInput(
                fieldF12(), new BigDecimal("1000.00"), new BigDecimal("900.00"), MADE_TEA_PCT
        ));

        assertEquals(new BigDecimal("250.00"), row.kgPerHectare());
    }

    @Test
    void calculatesEstimatedMadeTeaAt22Percent() {
        FieldYieldReportRow row = FieldYieldCalculator.buildRow(new FieldYieldInput(
                fieldF12(), new BigDecimal("1000.00"), new BigDecimal("900.00"), MADE_TEA_PCT
        ));

        assertEquals(new BigDecimal("220.00"), row.madeTeaKg());
    }

    @Test
    void flagsFallingYieldWhenLowerThanPreviousMonth() {
        FieldYieldReportRow row = FieldYieldCalculator.buildRow(new FieldYieldInput(
                fieldF12(), new BigDecimal("800.00"), new BigDecimal("1000.00"), MADE_TEA_PCT
        ));

        assertTrue(row.fallingYield());
    }

    @Test
    void doesNotFlagFallingYieldWhenPreviousMonthWasZero() {
        FieldYieldReportRow row = FieldYieldCalculator.buildRow(new FieldYieldInput(
                fieldF12(), new BigDecimal("500.00"), BigDecimal.ZERO, MADE_TEA_PCT
        ));

        assertFalse(row.fallingYield());
    }

    private Field fieldF12() {
        return new Field(1L, "F12", "North", new BigDecimal("4.00"),
                YieldCategory.HIGH, 7, LocalDate.of(2026, 12, 3), true);
    }
}
