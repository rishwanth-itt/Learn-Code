package com.teaworks.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;

@Repository
public class DashboardRepository {

    private final JdbcTemplate jdbcTemplate;

    public DashboardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int countPendingRechecks() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM recheck_requests WHERE status = 'PENDING'",
                Integer.class
        );
        return count != null ? count : 0;
    }

    public BigDecimal findLastFinalisedWeekTotal() {
        BigDecimal total = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(net_payable), 0.00)
                FROM wage_slips
                WHERE status = 'FINALISED'
                  AND week_start = (SELECT MAX(week_start) FROM wage_slips WHERE status = 'FINALISED')
                """,
                BigDecimal.class
        );
        return total != null ? total : BigDecimal.ZERO;
    }

    public int countPresentPluckersOnDate(LocalDate date) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM attendance
                WHERE work_date = ? AND status IN ('PRESENT', 'HALF_DAY')
                """,
                Integer.class,
                Date.valueOf(date)
        );
        return count != null ? count : 0;
    }

    public BigDecimal sumNetKgOnDate(LocalDate date) {
        BigDecimal total = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(net_kg), 0.00) FROM weighments WHERE work_date = ?",
                BigDecimal.class,
                Date.valueOf(date)
        );
        return total != null ? total : BigDecimal.ZERO;
    }

    public int countClosedDaysWithoutWageRun() {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(DISTINCT wd.work_date)
                FROM work_days wd
                WHERE wd.closed = TRUE
                  AND NOT EXISTS (
                      SELECT 1 FROM wage_slips ws
                      WHERE wd.work_date BETWEEN ws.week_start AND ws.week_end
                  )
                """,
                Integer.class
        );
        return count != null ? count : 0;
    }

    public int countDraftSlips() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wage_slips WHERE status = 'DRAFT'",
                Integer.class
        );
        return count != null ? count : 0;
    }
}
