package com.teaworks.service.wage;

import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.RateCard;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class IncentiveRule extends WageRule {

    public static final String CODE = "INCENTIVE";

    @Override
    public String ruleCode() {
        return CODE;
    }

    @Override
    public void apply(WageCalculationContext context) {
        BigDecimal totalExtraKg = BigDecimal.ZERO;
        BigDecimal totalIncentive = BigDecimal.ZERO;

        for (DailyPluckSummary day : context.dailySummaries()) {
            if (day.dayFraction().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            RateCard rate = requireRate(day, context.plucker().pluckerCode());
            BigDecimal extraKg = computeExtraKg(day, rate);
            if (extraKg.compareTo(BigDecimal.ZERO) > 0) {
                totalExtraKg = totalExtraKg.add(extraKg);
                totalIncentive = totalIncentive.add(scaleMoney(extraKg.multiply(rate.incentivePerKg())));
            }
        }

        BigDecimal scaledIncentive = scaleMoney(totalIncentive);
        context.setIncentiveTotal(scaledIncentive);
        context.addToPay(scaledIncentive);
        context.addLine(CODE, scaleMoney(totalExtraKg) + " kg above daily target", scaledIncentive);
    }

    private BigDecimal computeExtraKg(DailyPluckSummary day, RateCard rate) {
        BigDecimal target = rate.effectiveTarget(day.attendanceStatus());
        BigDecimal diff = day.netKg().subtract(target);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
    }
}
