package com.teaworks.repository;

import com.teaworks.model.AttendanceMark;
import com.teaworks.model.AttendanceRecord;
import com.teaworks.model.AttendanceStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class AttendanceRepository {

    private static final RowMapper<AttendanceRecord> ATTENDANCE_MAPPER = (rs, rowNum) -> new AttendanceRecord(
            rs.getLong("plucker_id"),
            rs.getString("plucker_code"),
            rs.getString("full_name"),
            rs.getDate("work_date").toLocalDate(),
            AttendanceStatus.valueOf(rs.getString("status"))
    );

    private final JdbcTemplate jdbcTemplate;

    public AttendanceRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void upsert(AttendanceMark mark) {
        jdbcTemplate.update(
                """
                INSERT INTO attendance (work_date, plucker_id, status, marked_by)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    status = VALUES(status),
                    marked_by = VALUES(marked_by)
                """,
                Date.valueOf(mark.workDate()), mark.pluckerId(), mark.status().name(), mark.supervisorId()
        );
    }

    public List<AttendanceRecord> findByDateAndGroup(LocalDate workDate, long groupId) {
        return jdbcTemplate.query(
                """
                SELECT a.plucker_id, p.plucker_code, p.full_name, a.work_date, a.status
                FROM attendance a
                JOIN pluckers p ON p.id = a.plucker_id
                WHERE a.work_date = ? AND p.group_id = ?
                ORDER BY p.plucker_code
                """,
                ATTENDANCE_MAPPER,
                Date.valueOf(workDate), groupId
        );
    }

    public Optional<AttendanceStatus> findStatusByPluckerAndDate(LocalDate workDate, long pluckerId) {
        return jdbcTemplate.query(
                "SELECT status FROM attendance WHERE work_date = ? AND plucker_id = ?",
                (rs, rowNum) -> AttendanceStatus.valueOf(rs.getString("status")),
                Date.valueOf(workDate), pluckerId
        ).stream().findFirst();
    }
}
