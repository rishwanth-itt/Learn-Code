package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PluckerWeighmentView(
        long id,
        LocalDate workDate,
        int roundNo,
        String fieldCode,
        BigDecimal grossKg,
        BigDecimal tareKg,
        BigDecimal wetLeafKg,
        BigDecimal rejectedKg,
        BigDecimal netKg
) {
}
