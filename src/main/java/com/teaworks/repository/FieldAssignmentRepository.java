package com.teaworks.repository;

import com.teaworks.model.FieldAssignmentEntry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;

@Repository
public class FieldAssignmentRepository {

    private final JdbcTemplate jdbcTemplate;

    public FieldAssignmentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isPluckerAssignedOnDate(LocalDate workDate, long pluckerId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM field_assignments WHERE work_date = ? AND plucker_id = ?",
                Integer.class,
                Date.valueOf(workDate), pluckerId
        );
        return count != null && count > 0;
    }

    public boolean isPluckerAssignedToFieldOnDate(LocalDate workDate, long pluckerId, long fieldId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM field_assignments WHERE work_date = ? AND plucker_id = ? AND field_id = ?",
                Integer.class,
                Date.valueOf(workDate), pluckerId, fieldId
        );
        return count != null && count > 0;
    }

    public void create(FieldAssignmentEntry entry) {
        jdbcTemplate.update(
                """
                INSERT INTO field_assignments (work_date, group_id, plucker_id, field_id, assigned_by)
                VALUES (?, ?, ?, ?, ?)
                """,
                Date.valueOf(entry.workDate()),
                entry.groupId(),
                entry.pluckerId(),
                entry.fieldId(),
                entry.supervisorId()
        );
    }

    public void updateLastPluckedDates(LocalDate workDate, String division) {
        jdbcTemplate.update(
                """
                UPDATE fields f
                JOIN field_assignments fa ON fa.field_id = f.id
                SET f.last_plucked_date = ?
                WHERE fa.work_date = ?
                  AND f.division = ?
                  AND (f.last_plucked_date IS NULL OR f.last_plucked_date < ?)
                """,
                Date.valueOf(workDate), Date.valueOf(workDate), division, Date.valueOf(workDate)
        );
    }
}
