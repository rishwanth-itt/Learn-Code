package com.teaworks.repository;

import com.teaworks.model.Basket;
import com.teaworks.model.Field;
import com.teaworks.model.NewFieldRequest;
import com.teaworks.model.NewPluckerRequest;
import com.teaworks.model.Plucker;
import com.teaworks.model.PluckerGroup;
import com.teaworks.model.YieldCategory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.List;
import java.util.Optional;

@Repository
public class MasterDataRepository {

    private static final RowMapper<PluckerGroup> GROUP_MAPPER = (rs, rowNum) -> new PluckerGroup(
            rs.getLong("id"),
            rs.getString("group_code"),
            rs.getString("name"),
            rs.getString("division"),
            rs.getBoolean("active")
    );

    private static final RowMapper<Plucker> PLUCKER_MAPPER = (rs, rowNum) -> new Plucker(
            rs.getLong("id"),
            rs.getString("plucker_code"),
            rs.getObject("user_id", Long.class),
            rs.getString("full_name"),
            rs.getLong("group_id"),
            rs.getLong("default_basket_id"),
            rs.getDate("join_date").toLocalDate(),
            rs.getBoolean("active")
    );

    private static final RowMapper<Field> FIELD_MAPPER = (rs, rowNum) -> {
        Date lastPlucked = rs.getDate("last_plucked_date");
        return new Field(
                rs.getLong("id"),
                rs.getString("field_code"),
                rs.getString("division"),
                rs.getBigDecimal("area_hectares"),
                YieldCategory.valueOf(rs.getString("yield_category")),
                rs.getInt("plucking_cycle_days"),
                lastPlucked != null ? lastPlucked.toLocalDate() : null,
                rs.getBoolean("active")
        );
    };

    private final JdbcTemplate jdbcTemplate;

    public MasterDataRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<PluckerGroup> findAllGroups() {
        return jdbcTemplate.query(
                "SELECT id, group_code, name, division, active FROM plucker_groups ORDER BY group_code",
                GROUP_MAPPER
        );
    }

    public Optional<PluckerGroup> findGroupByCode(String groupCode) {
        return jdbcTemplate.query(
                "SELECT id, group_code, name, division, active FROM plucker_groups WHERE group_code = ?",
                GROUP_MAPPER,
                groupCode
        ).stream().findFirst();
    }

    public List<Plucker> findActivePluckersByGroup(long groupId) {
        return jdbcTemplate.query(
                """
                SELECT id, plucker_code, user_id, full_name, group_id, default_basket_id, join_date, active
                FROM pluckers
                WHERE group_id = ? AND active = TRUE
                ORDER BY plucker_code
                """,
                PLUCKER_MAPPER,
                groupId
        );
    }

    public List<Plucker> findAllActivePluckers() {
        return jdbcTemplate.query(
                """
                SELECT id, plucker_code, user_id, full_name, group_id, default_basket_id, join_date, active
                FROM pluckers
                WHERE active = TRUE
                ORDER BY plucker_code
                """,
                PLUCKER_MAPPER
        );
    }

    public Optional<Plucker> findPluckerByCode(String pluckerCode) {
        return jdbcTemplate.query(
                """
                SELECT id, plucker_code, user_id, full_name, group_id, default_basket_id, join_date, active
                FROM pluckers
                WHERE plucker_code = ?
                """,
                PLUCKER_MAPPER,
                pluckerCode
        ).stream().findFirst();
    }

    public Optional<Plucker> findPluckerByUserId(long userId) {
        return jdbcTemplate.query(
                """
                SELECT id, plucker_code, user_id, full_name, group_id, default_basket_id, join_date, active
                FROM pluckers
                WHERE user_id = ?
                """,
                PLUCKER_MAPPER,
                userId
        ).stream().findFirst();
    }

    public void createPlucker(NewPluckerRequest request) {
        jdbcTemplate.update(
                """
                INSERT INTO pluckers (plucker_code, user_id, full_name, group_id, default_basket_id, join_date)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                request.pluckerCode(),
                request.userId(),
                request.fullName(),
                request.groupId(),
                request.defaultBasketId(),
                Date.valueOf(request.joinDate())
        );
    }

    public List<Field> findAllFields() {
        return jdbcTemplate.query(
                """
                SELECT id, field_code, division, area_hectares, yield_category,
                       plucking_cycle_days, last_plucked_date, active
                FROM fields
                ORDER BY field_code
                """,
                FIELD_MAPPER
        );
    }

    public List<Field> findActiveFields() {
        return jdbcTemplate.query(
                """
                SELECT id, field_code, division, area_hectares, yield_category,
                       plucking_cycle_days, last_plucked_date, active
                FROM fields
                WHERE active = TRUE
                ORDER BY field_code
                """,
                FIELD_MAPPER
        );
    }

    public Optional<Field> findFieldByCode(String fieldCode) {
        return jdbcTemplate.query(
                """
                SELECT id, field_code, division, area_hectares, yield_category,
                       plucking_cycle_days, last_plucked_date, active
                FROM fields
                WHERE field_code = ?
                """,
                FIELD_MAPPER,
                fieldCode
        ).stream().findFirst();
    }

    public void createField(NewFieldRequest request) {
        jdbcTemplate.update(
                """
                INSERT INTO fields (field_code, division, area_hectares, yield_category, plucking_cycle_days)
                VALUES (?, ?, ?, ?, ?)
                """,
                request.fieldCode(),
                request.division(),
                request.areaHectares(),
                request.yieldCategory().name(),
                request.cycleDays()
        );
    }

    public Long findDefaultBasketId() {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM baskets WHERE active = TRUE ORDER BY id LIMIT 1",
                Long.class
        );
    }

    public Optional<Basket> findBasketById(long basketId) {
        return jdbcTemplate.query(
                "SELECT id, basket_type, tare_weight_kg, active FROM baskets WHERE id = ?",
                (rs, rowNum) -> new Basket(
                        rs.getLong("id"),
                        rs.getString("basket_type"),
                        rs.getBigDecimal("tare_weight_kg"),
                        rs.getBoolean("active")
                ),
                basketId
        ).stream().findFirst();
    }
}
