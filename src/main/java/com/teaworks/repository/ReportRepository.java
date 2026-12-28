package com.teaworks.repository;

import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.DateRange;
import com.teaworks.model.RotationFairnessRow;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ReportRepository {

    public record PluckerDayWorkRow(
            long pluckerId,
            String pluckerCode,
            String fullName,
            String groupCode,
            Optional<LocalDate> workDate,
            Optional<AttendanceStatus> status,
            BigDecimal netKg
    ) {
    }

    private final JdbcTemplate jdbcTemplate;

    public ReportRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<Long, BigDecimal> sumNetKgByField(DateRange range) {
        Map<Long, BigDecimal> totals = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT field_id, COALESCE(SUM(net_kg), 0.00) AS total_net
                FROM weighments
                WHERE work_date BETWEEN ? AND ?
                GROUP BY field_id
                """,
                rs -> {
                    totals.put(rs.getLong("field_id"), rs.getBigDecimal("total_net"));
                },
                Date.valueOf(range.fromDate()), Date.valueOf(range.toDate())
        );
        return totals;
    }

    public List<PluckerDayWorkRow> findPluckerDailyWork(DateRange range) {
        return jdbcTemplate.query(
                """
                SELECT p.id AS plucker_id, p.plucker_code, p.full_name, g.group_code,
                       a.work_date, a.status, COALESCE(SUM(w.net_kg), 0.00) AS day_net_kg
                FROM pluckers p
                JOIN plucker_groups g ON g.id = p.group_id
                LEFT JOIN attendance a ON a.plucker_id = p.id AND a.work_date BETWEEN ? AND ?
                LEFT JOIN weighments w ON w.plucker_id = p.id AND w.work_date = a.work_date
                WHERE p.active = TRUE
                GROUP BY p.id, p.plucker_code, p.full_name, g.group_code, a.work_date, a.status
                ORDER BY p.plucker_code, a.work_date
                """,
                (rs, rowNum) -> {
                    Date workDate = rs.getDate("work_date");
                    String rawStatus = rs.getString("status");
                    return new PluckerDayWorkRow(
                            rs.getLong("plucker_id"),
                            rs.getString("plucker_code"),
                            rs.getString("full_name"),
                            rs.getString("group_code"),
                            Optional.ofNullable(workDate).map(Date::toLocalDate),
                            Optional.ofNullable(rawStatus).map(AttendanceStatus::valueOf),
                            rs.getBigDecimal("day_net_kg")
                    );
                },
                Date.valueOf(range.fromDate()), Date.valueOf(range.toDate())
        );
    }

    public List<RotationFairnessRow> findRotationFairness(DateRange range) {
        return jdbcTemplate.query(
                """
                SELECT p.plucker_code, p.full_name, g.group_code,
                       SUM(CASE WHEN f.yield_category = 'HIGH' THEN 1 ELSE 0 END) AS high_cnt,
                       SUM(CASE WHEN f.yield_category = 'MEDIUM' THEN 1 ELSE 0 END) AS med_cnt,
                       SUM(CASE WHEN f.yield_category = 'LOW' THEN 1 ELSE 0 END) AS low_cnt
                FROM pluckers p
                JOIN plucker_groups g ON g.id = p.group_id
                LEFT JOIN field_assignments fa ON fa.plucker_id = p.id AND fa.work_date BETWEEN ? AND ?
                LEFT JOIN fields f ON f.id = fa.field_id
                WHERE p.active = TRUE
                GROUP BY p.id, p.plucker_code, p.full_name, g.group_code
                ORDER BY p.plucker_code
                """,
                (rs, rowNum) -> new RotationFairnessRow(
                        rs.getString("plucker_code"),
                        rs.getString("full_name"),
                        rs.getString("group_code"),
                        rs.getInt("high_cnt"),
                        rs.getInt("med_cnt"),
                        rs.getInt("low_cnt")
                ),
                Date.valueOf(range.fromDate()), Date.valueOf(range.toDate())
        );
    }
}
