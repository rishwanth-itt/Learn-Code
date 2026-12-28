package com.teaworks.model;

public record AuditEntry(
        AuditAction action,
        String entityName,
        String entityId,
        Long pluckerId,
        String oldValue,
        String newValue,
        Long performedBy,
        String reason
) {
    public static AuditEntry forLogin(long userId, String username) {
        return new AuditEntry(
                AuditAction.LOGIN, "users", String.valueOf(userId),
                null, null, "Logged in: " + username, userId, "User login"
        );
    }

    public static AuditEntry forAccountLock(long userId, String username, int attempts) {
        return new AuditEntry(
                AuditAction.ACCOUNT_LOCK, "users", String.valueOf(userId),
                null, "locked=false", "locked=true (attempts=" + attempts + ")",
                userId, "Exceeded failed login limit for " + username
        );
    }

    public static AuditEntry forUserChange(
            AuditAction action,
            long targetUserId,
            String oldValue,
            String newValue,
            long performedBy,
            String reason
    ) {
        return new AuditEntry(
                action, "users", String.valueOf(targetUserId),
                null, oldValue, newValue, performedBy, reason
        );
    }

    public static AuditEntry forFieldAssignment(
            String groupCode,
            String fieldCode,
            int assignedCount,
            long supervisorId
    ) {
        return new AuditEntry(
                AuditAction.CREATE, "field_assignments", groupCode + "->" + fieldCode,
                null, null, "Assigned " + assignedCount + " pluckers from " + groupCode + " to " + fieldCode,
                supervisorId, "Daily field assignment"
        );
    }

    public static AuditEntry forLeafRejection(LeafRejectionInput input) {
        return new AuditEntry(
                AuditAction.LEAF_REJECTION, "weighments", String.valueOf(input.weighmentId()),
                input.pluckerId(), null, input.rejectedDetails(), input.supervisorId(), input.reason()
        );
    }

    public static AuditEntry forWeighmentCorrection(CorrectionAuditInput input) {
        return new AuditEntry(
                AuditAction.CORRECTION, "weighments", String.valueOf(input.weighmentId()),
                input.pluckerId(), input.oldValue(), input.newValue(), input.correctedBy(), input.reason()
        );
    }

    public static AuditEntry forFinaliseWeek(String weekRange, int slipCount, long clerkId) {
        return new AuditEntry(
                AuditAction.FINALISE, "wage_slips", weekRange,
                null, "status=DRAFT", "status=FINALISED (" + slipCount + " slips)",
                clerkId, "Weekly payroll finalised"
        );
    }

    public static AuditEntry forRecheckEvent(RecheckAuditInput input) {
        return new AuditEntry(
                input.action(), "recheck_requests", input.requestCode(),
                input.pluckerId(), null, input.details(), input.actorId(), input.reason()
        );
    }
}
