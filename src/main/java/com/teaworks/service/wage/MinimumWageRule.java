package com.teaworks.service.wage;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class MinimumWageRule extends WageRule {

    public static final String CODE = "MINIMUM_WAGE";

    @Override
    public String ruleCode() {
        return CODE;
    }

    @Override
    public void apply(WageCalculationContext context) {
        BigDecimal floor = context.minimumWageFloor();
        BigDecimal shortfall = scaleMoney(floor.subtract(context.runningPay()));
        if (shortfall.compareTo(BigDecimal.ZERO) <= 0) {
            context.addLine(CODE, "Floor Rs " + floor + " - no top-up needed", BigDecimal.ZERO);
            return;
        }
        context.addToPay(shortfall);
        context.addLine(CODE, "Top-up to floor Rs " + floor, shortfall);
    }
}
