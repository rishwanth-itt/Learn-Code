package com.teaworks.util;

import com.teaworks.model.AdjustmentDeltaInput;
import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.RateCard;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class AdjustmentCalculator {

    private static final int SCALE = 2;
    private static final BigDecimal HALF_DIVISOR = new BigDecimal("2");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private AdjustmentCalculator() {
    }

    public static BigDecimal calculateDelta(AdjustmentDeltaInput input) {
        RateCard rate = input.rateCard();
        if (rate == null || !input.attendanceStatus().canBeAssigned()) {
            return BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal target = effectiveTarget(rate, input.attendanceStatus());
        BigDecimal extraBefore = extraAboveTarget(input.dayTotalBeforeKg(), target);
        BigDecimal dayTotalAfter = input.dayTotalBeforeKg()
                .subtract(input.oldWeighmentNetKg())
                .add(input.newWeighmentNetKg());
        BigDecimal extraAfter = extraAboveTarget(dayTotalAfter, target);
        BigDecimal extraDelta = extraAfter.subtract(extraBefore);
        return applyIncentiveAndBonus(extraDelta, rate);
    }

    private static BigDecimal effectiveTarget(RateCard rate, AttendanceStatus status) {
        if (status == AttendanceStatus.HALF_DAY) {
            return rate.dailyTargetKg().divide(HALF_DIVISOR, SCALE, RoundingMode.HALF_UP);
        }
        return rate.dailyTargetKg();
    }

    private static BigDecimal extraAboveTarget(BigDecimal totalKg, BigDecimal targetKg) {
        BigDecimal diff = totalKg.subtract(targetKg);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
    }

    private static BigDecimal applyIncentiveAndBonus(BigDecimal extraDelta, RateCard rate) {
        BigDecimal incentiveDelta = extraDelta.multiply(rate.incentivePerKg())
                .setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal seasonDelta = incentiveDelta.multiply(rate.seasonBonusPct())
                .divide(ONE_HUNDRED, SCALE, RoundingMode.HALF_UP);
        return incentiveDelta.add(seasonDelta).setScale(SCALE, RoundingMode.HALF_UP);
    }
}
