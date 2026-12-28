package com.teaworks.model;

public record CorrectionAuditInput(
        long weighmentId,
        long pluckerId,
        String oldValue,
        String newValue,
        long correctedBy,
        String reason
) {
}
