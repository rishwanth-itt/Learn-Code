package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Weighment(
        long id,
        LocalDate workDate,
        int roundNo,
        long pluckerId,
        long fieldId,
        long basketId,
        BigDecimal grossKg,
        BigDecimal tareKg,
        BigDecimal wetLeafPct,
        BigDecimal wetLeafKg,
        BigDecimal rejectedKg,
        String rejectionReason,
        BigDecimal netKg,
        long enteredBy
) {
}
