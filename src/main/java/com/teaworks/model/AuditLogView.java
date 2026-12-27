package com.teaworks.model;

import java.time.LocalDateTime;

public record AuditLogView(
        long id,
        AuditAction action,
        String entityName,
        String entityId,
        String pluckerCode,
        String oldValue,
        String newValue,
        String performedByUsername,
        String reason,
        LocalDateTime createdAt
) {
}
