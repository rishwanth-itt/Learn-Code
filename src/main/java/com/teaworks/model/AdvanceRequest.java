package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AdvanceRequest(
        String pluckerCode,
        BigDecimal amount,
        LocalDate dateGiven,
        BigDecimal weeklyInstalment
) {
}
