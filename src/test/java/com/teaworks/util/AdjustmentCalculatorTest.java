package com.teaworks.util;

import com.teaworks.model.AdjustmentDeltaInput;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.RateCard;
import com.teaworks.model.SeasonType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdjustmentCalculatorTest {

    private static final RateCard PEAK_RATE = new RateCard(
            1L, SeasonType.PEAK, new BigDecimal("25.00"), new BigDecimal("250.00"),
            new BigDecimal("6.00"), new BigDecimal("10.00"), LocalDate.of(2026, 4, 1), null
    );

    @Test
    void calculatesIncentivePlusPeakBonusMatchingExample5() {
        BigDecimal delta = AdjustmentCalculator.calculateDelta(new AdjustmentDeltaInput(
                new BigDecimal("26.00"), new BigDecimal("6.00"), new BigDecimal("10.00"),
                AttendanceStatus.PRESENT, PEAK_RATE
        ));

        assertEquals(new BigDecimal("26.40"), delta);
    }

    @Test
    void paysOnlyForExtraKgCrossingTarget() {
        BigDecimal delta = AdjustmentCalculator.calculateDelta(new AdjustmentDeltaInput(
                new BigDecimal("23.00"), new BigDecimal("6.00"), new BigDecimal("10.00"),
                AttendanceStatus.PRESENT, PEAK_RATE
        ));

        assertEquals(new BigDecimal("13.20"), delta);
    }

    @Test
    void returnsZeroWhenStillBelowDailyTarget() {
        BigDecimal delta = AdjustmentCalculator.calculateDelta(new AdjustmentDeltaInput(
                new BigDecimal("18.00"), new BigDecimal("6.00"), new BigDecimal("10.00"),
                AttendanceStatus.PRESENT, PEAK_RATE
        ));

        assertEquals(new BigDecimal("0.00"), delta);
    }
}
