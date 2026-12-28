package com.teaworks.model;

public record RecheckAuditInput(
        AuditAction action,
        String requestCode,
        long pluckerId,
        String details,
        long actorId,
        String reason
) {
}
