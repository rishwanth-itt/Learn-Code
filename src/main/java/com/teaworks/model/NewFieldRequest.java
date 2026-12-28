package com.teaworks.model;

import java.math.BigDecimal;

public record NewFieldRequest(
        String fieldCode,
        String division,
        BigDecimal areaHectares,
        YieldCategory yieldCategory,
        int cycleDays
) {
}
