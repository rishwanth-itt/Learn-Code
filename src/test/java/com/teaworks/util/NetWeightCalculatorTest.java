package com.teaworks.util;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.NetWeightBreakdown;
import com.teaworks.model.NetWeightInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NetWeightCalculatorTest {

    private static final BigDecimal TARE = new BigDecimal("1.20");
    private static final BigDecimal WET_PCT = new BigDecimal("5.00");

    @Test
    void calculatesNetWeightMatchingExample1() {
        NetWeightBreakdown result = NetWeightCalculator.calculate(
                new NetWeightInput(new BigDecimal("12.40"), TARE, WET_PCT, BigDecimal.ZERO)
        );

        assertEquals(new BigDecimal("10.64"), result.netKg());
    }

    @Test
    void calculatesWetLeafDeductionMatchingExample1() {
        NetWeightBreakdown result = NetWeightCalculator.calculate(
                new NetWeightInput(new BigDecimal("12.40"), TARE, WET_PCT, BigDecimal.ZERO)
        );

        assertEquals(new BigDecimal("0.56"), result.wetLeafKg());
    }

    @Test
    void subtractsRejectedLeafMatchingExample2() {
        NetWeightBreakdown result = NetWeightCalculator.calculate(
                new NetWeightInput(new BigDecimal("12.40"), TARE, WET_PCT, new BigDecimal("1.00"))
        );

        assertEquals(new BigDecimal("9.64"), result.netKg());
    }

    @Test
    void rejectsGrossWeightNotGreaterThanTare() {
        NetWeightInput invalid = new NetWeightInput(TARE, TARE, WET_PCT, BigDecimal.ZERO);

        assertThrows(ValidationException.class, () -> NetWeightCalculator.calculate(invalid));
    }

    @Test
    void rejectsNegativeRejectedLeaf() {
        NetWeightInput invalid = new NetWeightInput(
                new BigDecimal("12.40"), TARE, WET_PCT, new BigDecimal("-0.50")
        );

        assertThrows(ValidationException.class, () -> NetWeightCalculator.calculate(invalid));
    }

    @Test
    void rejectsRejectedLeafExceedingLeafWeight() {
        NetWeightInput invalid = new NetWeightInput(
                new BigDecimal("12.40"), TARE, WET_PCT, new BigDecimal("12.00")
        );

        assertThrows(ValidationException.class, () -> NetWeightCalculator.calculate(invalid));
    }
}
