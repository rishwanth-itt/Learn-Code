package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Advance(
        long id,
        long pluckerId,
        BigDecimal amount,
        LocalDate dateGiven,
        BigDecimal weeklyInstalment,
        BigDecimal balance,
        AdvanceStatus status
) {
}
