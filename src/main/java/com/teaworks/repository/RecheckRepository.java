package com.teaworks.repository;

import com.teaworks.model.AttendanceStatus;
import com.teaworks.model.PluckerAttendanceView;
import com.teaworks.model.PluckerWeighmentView;
import com.teaworks.model.RecheckRequestView;
import com.teaworks.model.RecheckStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class RecheckRepository {

    public record NewRecheckRow(String requestCode, long weighmentId, long pluckerId, String reason) {
    }

    public record ReviewUpdate(long id, RecheckStatus status, long reviewerId, String note) {
    }

    public record NewAdjustmentRow(long pluckerId, long recheckRequestId, BigDecimal amount, String description) {
    }

    private static final RowMapper<RecheckRequestView> RECHECK_MAPPER = (rs, rowNum) -> new RecheckRequestView(
            rs.getLong("id"),
            rs.getString("request_code"),
            rs.getLong("weighment_id"),
            rs.getLong("plucker_id"),
            rs.getString("plucker_code"),
            rs.getDate("work_date").toLocalDate(),
            rs.getInt("round_no"),
            rs.getString("field_code"),
            rs.getBigDecimal("gross_kg"),
            rs.getBigDecimal("tare_kg"),
            rs.getBigDecimal("wet_leaf_kg"),
            rs.getBigDecimal("rejected_kg"),
            rs.getBigDecimal("net_kg"),
            rs.getString("reason"),
            RecheckStatus.valueOf(rs.getString("status")),
            rs.getString("review_note")
    );

    private static final String BASE_SELECT = """
            SELECT r.id, r.request_code, r.weighment_id, r.plucker_id, p.plucker_code,
                   w.work_date, w.round_no, f.field_code, w.gross_kg, w.tare_kg,
                   w.wet_leaf_kg, w.rejected_kg, w.net_kg, r.reason, r.status, r.review_note
            FROM recheck_requests r
            JOIN pluckers p ON p.id = r.plucker_id
            JOIN weighments w ON w.id = r.weighment_id
            JOIN fields f ON f.id = w.field_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public RecheckRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<PluckerAttendanceView> findAttendanceByPlucker(long pluckerId) {
        return jdbcTemplate.query(
                """
                SELECT a.work_date, a.status, f.field_code
                FROM attendance a
                LEFT JOIN field_assignments fa ON fa.plucker_id = a.plucker_id AND fa.work_date = a.work_date
                LEFT JOIN fields f ON f.id = fa.field_id
                WHERE a.plucker_id = ?
                ORDER BY a.work_date DESC
                LIMIT 30
                """,
                (rs, rowNum) -> new PluckerAttendanceView(
                        rs.getDate("work_date").toLocalDate(),
                        AttendanceStatus.valueOf(rs.getString("status")),
                        rs.getString("field_code")
                ),
                pluckerId
        );
    }

    public List<PluckerWeighmentView> findWeighmentsByPlucker(long pluckerId) {
        return jdbcTemplate.query(
                """
                SELECT w.id, w.work_date, w.round_no, f.field_code,
                       w.gross_kg, w.tare_kg, w.wet_leaf_kg, w.rejected_kg, w.net_kg
                FROM weighments w
                JOIN fields f ON f.id = w.field_id
                WHERE w.plucker_id = ?
                ORDER BY w.work_date DESC, w.round_no, w.id
                LIMIT 50
                """,
                (rs, rowNum) -> new PluckerWeighmentView(
                        rs.getLong("id"),
                        rs.getDate("work_date").toLocalDate(),
                        rs.getInt("round_no"),
                        rs.getString("field_code"),
                        rs.getBigDecimal("gross_kg"),
                        rs.getBigDecimal("tare_kg"),
                        rs.getBigDecimal("wet_leaf_kg"),
                        rs.getBigDecimal("rejected_kg"),
                        rs.getBigDecimal("net_kg")
                ),
                pluckerId
        );
    }

    public boolean existsForWeighment(long weighmentId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM recheck_requests WHERE weighment_id = ?",
                Integer.class,
                weighmentId
        );
        return count != null && count > 0;
    }

    public long nextSequenceNumber() {
        Long maxId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(id), 0) + 1 FROM recheck_requests", Long.class);
        return maxId != null ? maxId : 1L;
    }

    public void insert(NewRecheckRow row) {
        jdbcTemplate.update(
                """
                INSERT INTO recheck_requests (request_code, weighment_id, plucker_id, reason, status)
                VALUES (?, ?, ?, ?, 'PENDING')
                """,
                row.requestCode(), row.weighmentId(), row.pluckerId(), row.reason()
        );
    }

    public List<RecheckRequestView> findByStatus(RecheckStatus status) {
        return jdbcTemplate.query(
                BASE_SELECT + " WHERE r.status = ? ORDER BY r.created_at, r.id",
                RECHECK_MAPPER,
                status.name()
        );
    }

    public List<RecheckRequestView> findByPlucker(long pluckerId) {
        return jdbcTemplate.query(
                BASE_SELECT + " WHERE r.plucker_id = ? ORDER BY r.created_at DESC, r.id DESC",
                RECHECK_MAPPER,
                pluckerId
        );
    }

    public Optional<RecheckRequestView> findByCode(String requestCode) {
        return jdbcTemplate.query(
                BASE_SELECT + " WHERE r.request_code = ?",
                RECHECK_MAPPER,
                requestCode
        ).stream().findFirst();
    }

    public void updateReview(ReviewUpdate update) {
        jdbcTemplate.update(
                """
                UPDATE recheck_requests
                SET status = ?, reviewed_by = ?, review_note = ?, reviewed_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                update.status().name(), update.reviewerId(), update.note(), update.id()
        );
    }

    public void markCompleted(long requestId) {
        jdbcTemplate.update(
                "UPDATE recheck_requests SET status = 'COMPLETED' WHERE id = ?",
                requestId
        );
    }

    public void insertAdjustment(NewAdjustmentRow row) {
        jdbcTemplate.update(
                """
                INSERT INTO adjustments (plucker_id, recheck_request_id, amount, description, applied_slip_id)
                VALUES (?, ?, ?, ?, NULL)
                """,
                row.pluckerId(), row.recheckRequestId(), row.amount(), row.description()
        );
    }
}
