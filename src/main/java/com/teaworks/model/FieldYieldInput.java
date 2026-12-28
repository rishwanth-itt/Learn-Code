package com.teaworks.model;

import java.math.BigDecimal;

public record FieldYieldInput(
        Field field,
        BigDecimal currentNetKg,
        BigDecimal previousMonthNetKg,
        BigDecimal madeTeaPct
) {
}
