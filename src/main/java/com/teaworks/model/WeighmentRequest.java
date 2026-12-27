package com.teaworks.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record WeighmentRequest(
        LocalDate workDate,
        int roundNo,
        String fieldCode,
        String pluckerCode,
        BigDecimal grossKg,
        BigDecimal rejectedKg,
        String rejectionReason,
        long supervisorId
) {
}
