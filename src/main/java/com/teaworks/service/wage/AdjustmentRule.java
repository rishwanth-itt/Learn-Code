package com.teaworks.service.wage;

import com.teaworks.model.PendingAdjustment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class AdjustmentRule extends WageRule {

    public static final String CODE = "ADJUSTMENT";

    @Override
    public String ruleCode() {
        return CODE;
    }

    @Override
    public void apply(WageCalculationContext context) {
        List<PendingAdjustment> adjustments = context.pendingAdjustments();
        if (adjustments.isEmpty()) {
            context.addLine(CODE, "No adjustments this week", BigDecimal.ZERO);
            return;
        }
        for (PendingAdjustment adj : adjustments) {
            BigDecimal amount = scaleMoney(adj.amount());
            context.addToPay(amount);
            context.recordAdjustmentApplied(adj.id());
            context.addLine(CODE, adj.description(), amount);
        }
    }
}
