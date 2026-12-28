package com.teaworks.repository;

import com.teaworks.model.Advance;
import com.teaworks.model.AdvanceStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

@Repository
public class AdvanceRepository {

    private static final RowMapper<Advance> ADVANCE_MAPPER = (rs, rowNum) -> new Advance(
            rs.getLong("id"),
            rs.getLong("plucker_id"),
            rs.getBigDecimal("amount"),
            rs.getDate("date_given").toLocalDate(),
            rs.getBigDecimal("weekly_instalment"),
            rs.getBigDecimal("balance"),
            AdvanceStatus.valueOf(rs.getString("status"))
    );

    private final JdbcTemplate jdbcTemplate;

    public AdvanceRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void createAdvance(long pluckerId, BigDecimal amount, LocalDate dateGiven, BigDecimal weeklyInstalment) {
        jdbcTemplate.update(
                """
                INSERT INTO advances (plucker_id, amount, date_given, weekly_instalment, balance, status)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE')
                """,
                pluckerId, amount, Date.valueOf(dateGiven), weeklyInstalment, amount
        );
    }

    public List<Advance> findActiveByPlucker(long pluckerId) {
        return jdbcTemplate.query(
                """
                SELECT id, plucker_id, amount, date_given, weekly_instalment, balance, status
                FROM advances
                WHERE plucker_id = ? AND status = 'ACTIVE'
                ORDER BY date_given
                """,
                ADVANCE_MAPPER,
                pluckerId
        );
    }

    public void updateBalance(long advanceId, BigDecimal newBalance, AdvanceStatus status) {
        jdbcTemplate.update(
                "UPDATE advances SET balance = ?, status = ? WHERE id = ?",
                newBalance, status.name(), advanceId
        );
    }
}
