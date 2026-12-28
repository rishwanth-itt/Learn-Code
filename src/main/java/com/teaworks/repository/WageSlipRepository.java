package com.teaworks.repository;

import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.PendingAdjustment;
import com.teaworks.model.WageSlip;
import com.teaworks.model.WageSlipLine;
import com.teaworks.model.WageSlipStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
public class WageSlipRepository {

    public record DailyAttendanceNetRow(LocalDate workDate, AttendanceStatus status, BigDecimal netKg) {
    }

    private static final RowMapper<WageSlipLine> LINE_MAPPER = (rs, rowNum) -> new WageSlipLine(
            rs.getLong("id"),
            rs.getLong("wage_slip_id"),
            rs.getInt("line_order"),
            rs.getString("rule_code"),
            rs.getString("description"),
            rs.getBigDecimal("amount")
    );

    private static final RowMapper<WageSlip> SLIP_MAPPER = (rs, rowNum) -> new WageSlip(
            rs.getLong("id"),
            rs.getLong("plucker_id"),
            rs.getString("plucker_code"),
            rs.getString("full_name"),
            rs.getString("group_code"),
            rs.getDate("week_start").toLocalDate(),
            rs.getDate("week_end").toLocalDate(),
            rs.getBigDecimal("days_present"),
            rs.getBigDecimal("total_net_kg"),
            rs.getBigDecimal("net_payable"),
            rs.getBigDecimal("advance_instalment_due"),
            rs.getBigDecimal("advance_recovered"),
            rs.getBigDecimal("advance_balance_after"),
            WageSlipStatus.valueOf(rs.getString("status")),
            List.of()
    );

    private final JdbcTemplate jdbcTemplate;

    public WageSlipRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int countClosedDays(LocalDate weekStart, LocalDate weekEnd) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(DISTINCT work_date)
                FROM work_days
                WHERE work_date BETWEEN ? AND ? AND closed = TRUE
                """,
                Integer.class,
                Date.valueOf(weekStart), Date.valueOf(weekEnd)
        );
        return count != null ? count : 0;
    }

    public int countOpenWorkDays(LocalDate weekStart, LocalDate weekEnd) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM work_days
                WHERE work_date BETWEEN ? AND ? AND closed = FALSE
                """,
                Integer.class,
                Date.valueOf(weekStart), Date.valueOf(weekEnd)
        );
        return count != null ? count : 0;
    }

    public int countPendingRechecksForWeek(LocalDate weekStart, LocalDate weekEnd) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM recheck_requests r
                JOIN weighments w ON w.id = r.weighment_id
                WHERE w.work_date BETWEEN ? AND ? AND r.status = 'PENDING'
                """,
                Integer.class,
                Date.valueOf(weekStart), Date.valueOf(weekEnd)
        );
        return count != null ? count : 0;
    }

    public boolean hasFinalisedSlipsForWeek(LocalDate weekStart) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wage_slips WHERE week_start = ? AND status = 'FINALISED'",
                Integer.class,
                Date.valueOf(weekStart)
        );
        return count != null && count > 0;
    }

    public void deleteDraftSlipsForWeek(LocalDate weekStart) {
        jdbcTemplate.update(
                """
                UPDATE adjustments a
                JOIN wage_slips ws ON ws.id = a.applied_slip_id
                SET a.applied_slip_id = NULL
                WHERE ws.week_start = ? AND ws.status = 'DRAFT'
                """,
                Date.valueOf(weekStart)
        );
        jdbcTemplate.update(
                "DELETE FROM wage_slips WHERE week_start = ? AND status = 'DRAFT'",
                Date.valueOf(weekStart)
        );
    }

    public void deleteDraftSlipForPlucker(long pluckerId, LocalDate weekStart) {
        jdbcTemplate.update(
                """
                UPDATE adjustments a
                JOIN wage_slips ws ON ws.id = a.applied_slip_id
                SET a.applied_slip_id = NULL
                WHERE ws.plucker_id = ? AND ws.week_start = ? AND ws.status = 'DRAFT'
                """,
                pluckerId, Date.valueOf(weekStart)
        );
        jdbcTemplate.update(
                "DELETE FROM wage_slips WHERE plucker_id = ? AND week_start = ? AND status = 'DRAFT'",
                pluckerId, Date.valueOf(weekStart)
        );
    }

    public List<DailyAttendanceNetRow> findDailyNetForPlucker(
            long pluckerId,
            LocalDate weekStart,
            LocalDate weekEnd
    ) {
        return jdbcTemplate.query(
                """
                SELECT a.work_date, a.status, COALESCE(SUM(w.net_kg), 0.00) AS total_net_kg
                FROM attendance a
                LEFT JOIN weighments w ON w.plucker_id = a.plucker_id AND w.work_date = a.work_date
                WHERE a.plucker_id = ? AND a.work_date BETWEEN ? AND ?
                GROUP BY a.work_date, a.status
                ORDER BY a.work_date
                """,
                (rs, rowNum) -> new DailyAttendanceNetRow(
                        rs.getDate("work_date").toLocalDate(),
                        AttendanceStatus.valueOf(rs.getString("status")),
                        rs.getBigDecimal("total_net_kg")
                ),
                pluckerId, Date.valueOf(weekStart), Date.valueOf(weekEnd)
        );
    }

    public List<PendingAdjustment> findUnappliedAdjustments(long pluckerId) {
        return jdbcTemplate.query(
                """
                SELECT id, plucker_id, amount, description
                FROM adjustments
                WHERE plucker_id = ? AND applied_slip_id IS NULL
                ORDER BY id
                """,
                (rs, rowNum) -> new PendingAdjustment(
                        rs.getLong("id"),
                        rs.getLong("plucker_id"),
                        rs.getBigDecimal("amount"),
                        rs.getString("description")
                ),
                pluckerId
        );
    }

    public long insertSlip(WageSlip slip, long generatedBy) {
        String sql = """
                INSERT INTO wage_slips
                    (plucker_id, week_start, week_end, days_present, total_net_kg, net_payable,
                     advance_instalment_due, advance_recovered, advance_balance_after, status, generated_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'DRAFT', ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, slip.pluckerId());
            ps.setDate(2, Date.valueOf(slip.weekStart()));
            ps.setDate(3, Date.valueOf(slip.weekEnd()));
            ps.setBigDecimal(4, slip.daysPresent());
            ps.setBigDecimal(5, slip.totalNetKg());
            ps.setBigDecimal(6, slip.netPayable());
            ps.setBigDecimal(7, slip.advanceInstalmentDue());
            ps.setBigDecimal(8, slip.advanceRecovered());
            ps.setBigDecimal(9, slip.advanceBalanceAfter());
            ps.setLong(10, generatedBy);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey()).longValue();
    }

    public void insertSlipLines(long slipId, List<WageSlipLine> lines) {
        for (WageSlipLine line : lines) {
            jdbcTemplate.update(
                    """
                    INSERT INTO wage_slip_lines (wage_slip_id, line_order, rule_code, description, amount)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    slipId, line.lineOrder(), line.ruleCode(), line.description(), line.amount()
            );
        }
    }

    public void markAdjustmentsApplied(long slipId, List<Long> adjustmentIds) {
        for (Long adjustmentId : adjustmentIds) {
            jdbcTemplate.update(
                    "UPDATE adjustments SET applied_slip_id = ? WHERE id = ?",
                    slipId, adjustmentId
            );
        }
    }

    public List<WageSlip> findSlipsByWeek(LocalDate weekStart) {
        List<WageSlip> headers = jdbcTemplate.query(
                """
                SELECT ws.id, ws.plucker_id, p.plucker_code, p.full_name, g.group_code,
                       ws.week_start, ws.week_end, ws.days_present, ws.total_net_kg, ws.net_payable,
                       ws.advance_instalment_due, ws.advance_recovered, ws.advance_balance_after, ws.status
                FROM wage_slips ws
                JOIN pluckers p ON p.id = ws.plucker_id
                JOIN plucker_groups g ON g.id = p.group_id
                WHERE ws.week_start = ?
                ORDER BY p.plucker_code
                """,
                SLIP_MAPPER,
                Date.valueOf(weekStart)
        );
        return headers.stream().map(this::withLines).toList();
    }

    public Optional<WageSlip> findSlipByPluckerAndWeek(long pluckerId, LocalDate weekStart) {
        return findSlipsByWeek(weekStart).stream()
                .filter(s -> s.pluckerId() == pluckerId)
                .findFirst();
    }

    public List<WageSlip> findSlipsByPlucker(long pluckerId) {
        List<WageSlip> headers = jdbcTemplate.query(
                """
                SELECT ws.id, ws.plucker_id, p.plucker_code, p.full_name, g.group_code,
                       ws.week_start, ws.week_end, ws.days_present, ws.total_net_kg, ws.net_payable,
                       ws.advance_instalment_due, ws.advance_recovered, ws.advance_balance_after, ws.status
                FROM wage_slips ws
                JOIN pluckers p ON p.id = ws.plucker_id
                JOIN plucker_groups g ON g.id = p.group_id
                WHERE ws.plucker_id = ?
                ORDER BY ws.week_start DESC
                """,
                SLIP_MAPPER,
                pluckerId
        );
        return headers.stream().map(this::withLines).toList();
    }

    public void finaliseWeek(LocalDate weekStart, long clerkId) {
        jdbcTemplate.update(
                """
                UPDATE wage_slips
                SET status = 'FINALISED', finalised_by = ?, finalised_at = CURRENT_TIMESTAMP
                WHERE week_start = ? AND status = 'DRAFT'
                """,
                clerkId, Date.valueOf(weekStart)
        );
    }

    private WageSlip withLines(WageSlip slip) {
        List<WageSlipLine> lines = jdbcTemplate.query(
                """
                SELECT id, wage_slip_id, line_order, rule_code, description, amount
                FROM wage_slip_lines
                WHERE wage_slip_id = ?
                ORDER BY line_order
                """,
                LINE_MAPPER,
                slip.id()
        );
        return new WageSlip(
                slip.id(), slip.pluckerId(), slip.pluckerCode(), slip.pluckerName(), slip.groupCode(),
                slip.weekStart(), slip.weekEnd(), slip.daysPresent(), slip.totalNetKg(), slip.netPayable(),
                slip.advanceInstalmentDue(), slip.advanceRecovered(), slip.advanceBalanceAfter(),
                slip.status(), lines
        );
    }
}
