package com.teaworks.service.wage;

import com.teaworks.exception.ValidationException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class WageCalculator {

    private final Map<String, WageRule> rulesByCode;

    public WageCalculator(List<WageRule> rules) {
        this.rulesByCode = rules.stream()
                .collect(Collectors.toUnmodifiableMap(WageRule::ruleCode, Function.identity()));
    }

    public void calculate(WageCalculationContext context, List<String> orderedRuleCodes) {
        if (orderedRuleCodes == null || orderedRuleCodes.isEmpty()) {
            throw new ValidationException("Wage rule order is not configured.");
        }
        if (!MinimumWageRule.CODE.equals(orderedRuleCodes.getLast())) {
            throw new ValidationException("MINIMUM_WAGE must always be the last rule.");
        }
        for (String ruleCode : orderedRuleCodes) {
            WageRule rule = rulesByCode.get(ruleCode);
            if (rule == null) {
                throw new ValidationException("Unknown wage rule: " + ruleCode);
            }
            rule.apply(context);
        }
    }
}
