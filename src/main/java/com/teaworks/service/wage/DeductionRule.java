package com.teaworks.service.wage;

import com.teaworks.model.Advance;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DeductionRule extends WageRule {

    public static final String CODE = "DEDUCTION";

    @Override
    public String ruleCode() {
        return CODE;
    }

    @Override
    public void apply(WageCalculationContext context) {
        Advance advance = context.activeAdvance().orElse(null);
        if (advance == null || advance.balance().compareTo(BigDecimal.ZERO) <= 0) {
            context.addLine(CODE, "No active advance", BigDecimal.ZERO);
            return;
        }
        BigDecimal due = scaleMoney(advance.weeklyInstalment().min(advance.balance()));
        BigDecimal maxRecoverable = scaleMoney(context.runningPay().subtract(context.minimumWageFloor()));
        if (maxRecoverable.compareTo(BigDecimal.ZERO) < 0) {
            maxRecoverable = BigDecimal.ZERO;
        }
        BigDecimal recovered = scaleMoney(due.min(maxRecoverable));
        BigDecimal balanceAfter = scaleMoney(advance.balance().subtract(recovered));

        context.addToPay(recovered.negate());
        context.recordAdvanceDeduction(due, recovered, balanceAfter);
        String label = recovered.compareTo(due) < 0
                ? "Advance recovery (Rs " + due + " due, limited)"
                : "Advance recovery";
        context.addLine(CODE, label, recovered.negate());
    }
}
