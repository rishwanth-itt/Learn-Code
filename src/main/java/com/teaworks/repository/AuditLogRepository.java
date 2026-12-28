package com.teaworks.repository;

import com.teaworks.model.AuditAction;
import com.teaworks.model.AuditEntry;
import com.teaworks.model.AuditLogFilter;
import com.teaworks.model.AuditLogView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

@Repository
public class AuditLogRepository {

    private static final RowMapper<AuditLogView> VIEW_MAPPER = (rs, rowNum) -> new AuditLogView(
            rs.getLong("id"),
            AuditAction.valueOf(rs.getString("action_type")),
            rs.getString("entity_name"),
            rs.getString("entity_id"),
            rs.getString("plucker_code"),
            rs.getString("old_value"),
            rs.getString("new_value"),
            rs.getString("performed_by_username"),
            rs.getString("reason"),
            rs.getTimestamp("created_at").toLocalDateTime()
    );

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

    public List<AuditLogView> search(AuditLogFilter filter) {
        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.action_type, a.entity_name, a.entity_id,
                       p.plucker_code, a.old_value, a.new_value,
                       u.username AS performed_by_username, a.reason, a.created_at
                FROM audit_log a
                LEFT JOIN pluckers p ON p.id = a.plucker_id
                LEFT JOIN users u ON u.id = a.performed_by
                WHERE 1 = 1
                """);
        List<Object> params = new ArrayList<>();
        appendFilters(filter, sql, params);
        sql.append(" ORDER BY a.created_at DESC, a.id DESC LIMIT 100");
        return jdbcTemplate.query(sql.toString(), VIEW_MAPPER, params.toArray());
    }

    private void appendFilters(AuditLogFilter filter, StringBuilder sql, List<Object> params) {
        if (filter.fromDate() != null) {
            sql.append(" AND DATE(a.created_at) >= ?");
            params.add(Date.valueOf(filter.fromDate()));
        }
        if (filter.toDate() != null) {
            sql.append(" AND DATE(a.created_at) <= ?");
            params.add(Date.valueOf(filter.toDate()));
        }
        if (hasText(filter.username())) {
            sql.append(" AND u.username = ?");
            params.add(filter.username().trim());
        }
        if (hasText(filter.pluckerCode())) {
            sql.append(" AND p.plucker_code = ?");
            params.add(filter.pluckerCode().trim().toUpperCase());
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
