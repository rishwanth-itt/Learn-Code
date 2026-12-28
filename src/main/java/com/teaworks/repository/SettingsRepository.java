package com.teaworks.repository;

import com.teaworks.model.Setting;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class SettingsRepository {

    private final JdbcTemplate jdbcTemplate;

    public SettingsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Setting> findAllSettings() {
        return jdbcTemplate.query(
                "SELECT setting_key, setting_value, description FROM settings ORDER BY setting_key",
                (rs, rowNum) -> new Setting(
                        rs.getString("setting_key"),
                        rs.getString("setting_value"),
                        rs.getString("description")
                )
        );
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
