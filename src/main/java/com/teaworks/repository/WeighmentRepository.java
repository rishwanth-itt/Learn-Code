package com.teaworks.repository;

import com.teaworks.model.Weighment;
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
public class WeighmentRepository {

    private static final RowMapper<Weighment> WEIGHMENT_MAPPER = (rs, rowNum) -> new Weighment(
            rs.getLong("id"),
            rs.getDate("work_date").toLocalDate(),
            rs.getInt("round_no"),
            rs.getLong("plucker_id"),
            rs.getLong("field_id"),
            rs.getLong("basket_id"),
            rs.getBigDecimal("gross_kg"),
            rs.getBigDecimal("tare_kg"),
            rs.getBigDecimal("wet_leaf_pct"),
            rs.getBigDecimal("wet_leaf_kg"),
            rs.getBigDecimal("rejected_kg"),
            rs.getString("rejection_reason"),
            rs.getBigDecimal("net_kg"),
            rs.getLong("entered_by")
    );

    private final JdbcTemplate jdbcTemplate;

    public WeighmentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insert(Weighment weighment) {
        String sql = """
                INSERT INTO weighments
                    (work_date, round_no, plucker_id, field_id, basket_id,
                     gross_kg, tare_kg, wet_leaf_pct, wet_leaf_kg,
                     rejected_kg, rejection_reason, net_kg, entered_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setDate(1, Date.valueOf(weighment.workDate()));
            ps.setInt(2, weighment.roundNo());
            ps.setLong(3, weighment.pluckerId());
            ps.setLong(4, weighment.fieldId());
            ps.setLong(5, weighment.basketId());
            ps.setBigDecimal(6, weighment.grossKg());
            ps.setBigDecimal(7, weighment.tareKg());
            ps.setBigDecimal(8, weighment.wetLeafPct());
            ps.setBigDecimal(9, weighment.wetLeafKg());
            ps.setBigDecimal(10, weighment.rejectedKg());
            ps.setString(11, weighment.rejectionReason());
            ps.setBigDecimal(12, weighment.netKg());
            ps.setLong(13, weighment.enteredBy());
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey()).longValue();
    }

    public Optional<Weighment> findById(long weighmentId) {
        return jdbcTemplate.query(
                """
                SELECT id, work_date, round_no, plucker_id, field_id, basket_id,
                       gross_kg, tare_kg, wet_leaf_pct, wet_leaf_kg,
                       rejected_kg, rejection_reason, net_kg, entered_by
                FROM weighments
                WHERE id = ?
                """,
                WEIGHMENT_MAPPER,
                weighmentId
        ).stream().findFirst();
    }

    public List<Weighment> findByPluckerAndDate(long pluckerId, LocalDate workDate) {
        return jdbcTemplate.query(
                """
                SELECT id, work_date, round_no, plucker_id, field_id, basket_id,
                       gross_kg, tare_kg, wet_leaf_pct, wet_leaf_kg,
                       rejected_kg, rejection_reason, net_kg, entered_by
                FROM weighments
                WHERE plucker_id = ? AND work_date = ?
                ORDER BY round_no, id
                """,
                WEIGHMENT_MAPPER,
                pluckerId, Date.valueOf(workDate)
        );
    }

    public BigDecimal sumNetKgForPluckerOnDate(long pluckerId, LocalDate workDate) {
        BigDecimal total = jdbcTemplate.queryForObject(
                """
                SELECT COALESCE(SUM(net_kg), 0.00)
                FROM weighments
                WHERE plucker_id = ? AND work_date = ?
                """,
                BigDecimal.class,
                pluckerId, Date.valueOf(workDate)
        );
        return total != null ? total : BigDecimal.ZERO;
    }

    public void updateWeights(Weighment updated) {
        jdbcTemplate.update(
                """
                UPDATE weighments
                SET gross_kg = ?, wet_leaf_kg = ?, rejected_kg = ?, rejection_reason = ?, net_kg = ?
                WHERE id = ?
                """,
                updated.grossKg(),
                updated.wetLeafKg(),
                updated.rejectedKg(),
                updated.rejectionReason(),
                updated.netKg(),
                updated.id()
        );
    }
}
