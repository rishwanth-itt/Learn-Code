package com.teaworks.model;

import java.math.BigDecimal;

public record WeighmentCorrectionRequest(
        long weighmentId,
        BigDecimal newGrossKg,
        BigDecimal newRejectedKg,
        String newRejectionReason,
        String correctionReason,
        long correctedBy
) {
}
