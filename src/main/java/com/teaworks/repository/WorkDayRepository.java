package com.teaworks.repository;

import com.teaworks.model.OpenWorkDayRequest;
import com.teaworks.model.WorkDay;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.Optional;

@Repository
public class WorkDayRepository {

    private static final RowMapper<WorkDay> WORK_DAY_MAPPER = (rs, rowNum) -> new WorkDay(
            rs.getLong("id"),
            rs.getDate("work_date").toLocalDate(),
            rs.getString("division"),
            rs.getBigDecimal("wet_leaf_pct"),
            rs.getInt("total_rounds"),
            rs.getBoolean("closed")
    );

    private final JdbcTemplate jdbcTemplate;

    public WorkDayRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<WorkDay> findByDateAndDivision(LocalDate workDate, String division) {
        return jdbcTemplate.query(
                """
                SELECT id, work_date, division, wet_leaf_pct, total_rounds, closed
                FROM work_days
                WHERE work_date = ? AND division = ?
                """,
                WORK_DAY_MAPPER,
                Date.valueOf(workDate), division
        ).stream().findFirst();
    }

    public void create(OpenWorkDayRequest request) {
        jdbcTemplate.update(
                """
                INSERT INTO work_days (work_date, division, wet_leaf_pct, total_rounds, closed, opened_by)
                VALUES (?, ?, ?, ?, FALSE, ?)
                """,
                Date.valueOf(request.workDate()),
                request.division(),
                request.wetLeafPct(),
                request.totalRounds(),
                request.supervisorId()
        );
    }

    public void close(long workDayId, long supervisorId) {
        jdbcTemplate.update(
                """
                UPDATE work_days
                SET closed = TRUE, closed_by = ?, closed_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                supervisorId, workDayId
        );
    }
}
