package com.teaworks.model;

import java.math.BigDecimal;

public record WageSlipLine(
        long id,
        long wageSlipId,
        int lineOrder,
        String ruleCode,
        String description,
        BigDecimal amount
) {
}
