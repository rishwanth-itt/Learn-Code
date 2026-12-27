package com.teaworks.util;

import com.teaworks.exception.ValidationException;
import com.teaworks.model.NetWeightBreakdown;
import com.teaworks.model.NetWeightInput;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class NetWeightCalculator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int SCALE = 2;

    private NetWeightCalculator() {
    }

    public static NetWeightBreakdown calculate(NetWeightInput input) {
        validateWeights(input);
        BigDecimal leafKg = scale(input.grossKg().subtract(input.tareKg()));
        BigDecimal wetLeafKg = scale(
                leafKg.multiply(input.wetLeafPct()).divide(ONE_HUNDRED, SCALE, RoundingMode.HALF_UP)
        );
        ensureRejectedWithinLeaf(input.rejectedKg(), leafKg, wetLeafKg);
        BigDecimal netKg = scale(leafKg.subtract(wetLeafKg).subtract(input.rejectedKg()));
        return new NetWeightBreakdown(
                scale(input.grossKg()), scale(input.tareKg()), leafKg,
                scale(input.wetLeafPct()), wetLeafKg, scale(input.rejectedKg()), netKg
        );
    }

    private static void validateWeights(NetWeightInput input) {
        if (input.grossKg().compareTo(input.tareKg()) <= 0) {
            throw new ValidationException(
                    "Gross weight (" + input.grossKg() + " kg) must exceed basket tare (" + input.tareKg() + " kg)."
            );
        }
        if (input.rejectedKg().compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Rejected leaf cannot be negative.");
        }
    }

    private static void ensureRejectedWithinLeaf(BigDecimal rejectedKg, BigDecimal leafKg, BigDecimal wetLeafKg) {
        if (rejectedKg.compareTo(leafKg) > 0) {
            throw new ValidationException(
                    "Rejected leaf (" + rejectedKg + " kg) cannot exceed leaf weight (" + leafKg + " kg)."
            );
        }
        BigDecimal maxNetRejectable = leafKg.subtract(wetLeafKg);
        if (rejectedKg.compareTo(maxNetRejectable) > 0) {
            throw new ValidationException(
                    "Rejected leaf (" + rejectedKg + " kg) cannot exceed remaining weight after wet-leaf deduction ("
                            + maxNetRejectable + " kg)."
            );
        }
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
