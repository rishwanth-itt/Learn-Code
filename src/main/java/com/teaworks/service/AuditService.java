package com.teaworks.service;

import com.teaworks.model.AuditAction;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.AuditLogFilter;
import com.teaworks.model.AuditLogView;
import com.teaworks.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void recordLogin(long userId, String username) {
        auditLogRepository.insert(AuditEntry.forLogin(userId, username));
    }

    public void recordAccountLock(long userId, String username, int attempts) {
        auditLogRepository.insert(AuditEntry.forAccountLock(userId, username, attempts));
    }

    public void recordUserChange(
            AuditAction action,
            long targetUserId,
            String oldValue,
            String newValue,
            long performedBy,
            String reason
    ) {
        auditLogRepository.insert(
                AuditEntry.forUserChange(action, targetUserId, oldValue, newValue, performedBy, reason)
        );
    }

    public void recordFieldAssignment(String groupCode, String fieldCode, int assignedCount, long supervisorId) {
        auditLogRepository.insert(
                AuditEntry.forFieldAssignment(groupCode, fieldCode, assignedCount, supervisorId)
        );
    }

    public void recordLeafRejection(AuditEntry entry) {
        auditLogRepository.insert(entry);
    }

    public void recordWeighmentCorrection(AuditEntry entry) {
        auditLogRepository.insert(entry);
    }

    public void record(AuditEntry entry) {
        auditLogRepository.insert(entry);
    }

    public List<AuditLogView> searchAuditLog(AuditLogFilter filter) {
        return auditLogRepository.search(filter);
    }
}
