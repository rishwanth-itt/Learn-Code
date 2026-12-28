package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecheckRequestView(
        long id,
        String requestCode,
        long weighmentId,
        long pluckerId,
        String pluckerCode,
        LocalDate workDate,
        int roundNo,
        String fieldCode,
        BigDecimal grossKg,
        BigDecimal tareKg,
        BigDecimal wetLeafKg,
        BigDecimal rejectedKg,
        BigDecimal netKg,
        String reason,
        RecheckStatus status,
        String reviewNote
) {
}
