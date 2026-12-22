package com.teaworks.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class SettingsRepository {

    private final JdbcTemplate jdbcTemplate;

    public SettingsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String getSetting(String key, String defaultValue) {
        List<String> values = jdbcTemplate.queryForList(
                "SELECT setting_value FROM settings WHERE setting_key = ?",
                String.class,
                key
        );
        return values.isEmpty() ? defaultValue : values.getFirst();
    }

    public void updateSetting(String key, String value) {
        jdbcTemplate.update(
                "UPDATE settings SET setting_value = ? WHERE setting_key = ?",
                value, key
        );
    }

    public List<String> getEnabledRuleOrder() {
        return jdbcTemplate.queryForList(
                """
                SELECT rule_code
                FROM wage_rule_order
                WHERE enabled = TRUE
                ORDER BY execution_order
                """,
                String.class
        );
    }

    public void updateRuleOrder(List<String> orderedRuleCodes) {
        for (int i = 0; i < orderedRuleCodes.size(); i++) {
            jdbcTemplate.update(
                    "UPDATE wage_rule_order SET execution_order = ? WHERE rule_code = ?",
                    i + 1, orderedRuleCodes.get(i)
            );
        }
    }
}
