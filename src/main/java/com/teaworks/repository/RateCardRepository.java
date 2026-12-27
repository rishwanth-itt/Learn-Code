package com.teaworks.repository;

import com.teaworks.model.RateCard;
import com.teaworks.model.RateCardRequest;
import com.teaworks.model.SeasonType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class RateCardRepository {

    private static final RowMapper<RateCard> RATE_MAPPER = (rs, rowNum) -> {
        Date validTo = rs.getDate("valid_to");
        return new RateCard(
                rs.getLong("id"),
                SeasonType.valueOf(rs.getString("season_type")),
                rs.getBigDecimal("daily_target_kg"),
                rs.getBigDecimal("base_rate_per_day"),
                rs.getBigDecimal("incentive_per_kg"),
                rs.getBigDecimal("season_bonus_pct"),
                rs.getDate("valid_from").toLocalDate(),
                validTo != null ? validTo.toLocalDate() : null
        );
    };

    private final JdbcTemplate jdbcTemplate;

    public RateCardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<RateCard> findBySeasonType(SeasonType seasonType) {
        return jdbcTemplate.query(
                """
                SELECT id, season_type, daily_target_kg, base_rate_per_day, incentive_per_kg,
                       season_bonus_pct, valid_from, valid_to
                FROM rate_cards
                WHERE season_type = ?
                ORDER BY valid_from
                """,
                RATE_MAPPER,
                seasonType.name()
        );
    }

    public Optional<RateCard> findValidRateOnDate(SeasonType seasonType, LocalDate date) {
        return jdbcTemplate.query(
                """
                SELECT id, season_type, daily_target_kg, base_rate_per_day, incentive_per_kg,
                       season_bonus_pct, valid_from, valid_to
                FROM rate_cards
                WHERE season_type = ?
                  AND valid_from <= ?
                  AND (valid_to IS NULL OR valid_to >= ?)
                LIMIT 1
                """,
                RATE_MAPPER,
                seasonType.name(), Date.valueOf(date), Date.valueOf(date)
        ).stream().findFirst();
    }

    public void closeRate(long rateCardId, LocalDate validTo) {
        jdbcTemplate.update(
                "UPDATE rate_cards SET valid_to = ? WHERE id = ?",
                Date.valueOf(validTo), rateCardId
        );
    }

    public void insertRate(RateCardRequest request) {
        jdbcTemplate.update(
                """
                INSERT INTO rate_cards
                    (season_type, daily_target_kg, base_rate_per_day, incentive_per_kg, season_bonus_pct, valid_from, valid_to)
                VALUES (?, ?, ?, ?, ?, ?, NULL)
                """,
                request.seasonType().name(),
                request.dailyTargetKg(),
                request.baseRatePerDay(),
                request.incentivePerKg(),
                request.seasonBonusPct(),
                Date.valueOf(request.validFrom())
        );
    }

    public boolean isDateInsideFinalisedWeek(LocalDate date) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM wage_slips
                WHERE status = 'FINALISED'
                  AND week_start <= ?
                  AND week_end >= ?
                """,
                Integer.class,
                Date.valueOf(date), Date.valueOf(date)
        );
        return count != null && count > 0;
    }

    public boolean isPluckerDateInsideFinalisedWeek(long pluckerId, LocalDate date) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM wage_slips
                WHERE plucker_id = ?
                  AND status = 'FINALISED'
                  AND week_start <= ?
                  AND week_end >= ?
                """,
                Integer.class,
                pluckerId, Date.valueOf(date), Date.valueOf(date)
        );
        return count != null && count > 0;
    }

    public Optional<SeasonType> findSeasonTypeOnDate(LocalDate date) {
        return jdbcTemplate.query(
                """
                SELECT season_type
                FROM seasons
                WHERE start_date <= ? AND end_date >= ?
                LIMIT 1
                """,
                (rs, rowNum) -> SeasonType.valueOf(rs.getString("season_type")),
                Date.valueOf(date), Date.valueOf(date)
        ).stream().findFirst();
    }
}
