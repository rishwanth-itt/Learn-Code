package com.teaworks.service.wage;

import com.teaworks.model.DailyPluckSummary;
import com.teaworks.model.RateCard;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.Optional;

@Component
public class SeasonRule extends WageRule {

    public static final String CODE = "SEASON";
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    @Override
    public String ruleCode() {
        return CODE;
    }

    @Override
    public void apply(WageCalculationContext context) {
        Optional<RateCard> bonusRate = resolveHighestBonusRate(context);
        if (bonusRate.isEmpty() || context.incentiveTotal().compareTo(BigDecimal.ZERO) <= 0) {
            context.addLine(CODE, "No season bonus", BigDecimal.ZERO);
            return;
        }
        RateCard rate = bonusRate.get();
        BigDecimal bonus = scaleMoney(
                context.incentiveTotal().multiply(rate.seasonBonusPct())
                        .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP)
        );
        context.addToPay(bonus);
        String label = rate.seasonType() + ": +"
                + rate.seasonBonusPct().stripTrailingZeros().toPlainString() + "% of incentive";
        context.addLine(CODE, label, bonus);
    }

    private Optional<RateCard> resolveHighestBonusRate(WageCalculationContext context) {
        return context.dailySummaries().stream()
                .map(DailyPluckSummary::rateCard)
                .flatMap(Optional::stream)
                .filter(rate -> rate.seasonBonusPct().compareTo(BigDecimal.ZERO) > 0)
                .max(Comparator.comparing(RateCard::seasonBonusPct));
    }
}
