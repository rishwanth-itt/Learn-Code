package com.teaworks.repository;

import com.teaworks.model.AuditEntry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AuditLogRepository {

    private final JdbcTemplate jdbcTemplate;

    public AuditLogRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(AuditEntry entry) {
        String sql = """
                INSERT INTO audit_log
                    (action_type, entity_name, entity_id, plucker_id, old_value, new_value, performed_by, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                entry.action().name(),
                entry.entityName(),
                entry.entityId(),
                entry.pluckerId(),
                entry.oldValue(),
                entry.newValue(),
                entry.performedBy(),
                entry.reason()
        );
    }
}
