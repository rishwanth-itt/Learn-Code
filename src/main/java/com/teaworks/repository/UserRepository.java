package com.teaworks.repository;

import com.teaworks.model.Role;
import com.teaworks.model.User;
import com.teaworks.model.UserFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {

    private static final RowMapper<User> USER_MAPPER = (rs, rowNum) -> UserFactory.create(
            Role.valueOf(rs.getString("role")),
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("full_name"),
            rs.getString("password_hash"),
            rs.getInt("failed_attempts"),
            rs.getBoolean("locked"),
            rs.getBoolean("active")
    );

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<User> findByUsername(String username) {
        String sql = """
                SELECT id, username, full_name, role, password_hash, failed_attempts, locked, active
                FROM users
                WHERE username = ?
                """;
        return jdbcTemplate.query(sql, USER_MAPPER, username).stream().findFirst();
    }

    public List<User> findAll() {
        String sql = """
                SELECT id, username, full_name, role, password_hash, failed_attempts, locked, active
                FROM users
                ORDER BY role, username
                """;
        return jdbcTemplate.query(sql, USER_MAPPER);
    }

    public void create(String username, String fullName, Role role, String passwordHash) {
        String sql = """
                INSERT INTO users (username, full_name, role, password_hash)
                VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(sql, username, fullName, role.name(), passwordHash);
    }

    public void updateFailedAttempts(long userId, int failedAttempts, boolean locked) {
        String sql = """
                UPDATE users
                SET failed_attempts = ?, locked = ?
                WHERE id = ?
                """;
        jdbcTemplate.update(sql, failedAttempts, locked, userId);
    }

    public void unlockAccount(long userId) {
        updateFailedAttempts(userId, 0, false);
    }

    public void updatePasswordHash(long userId, String newPasswordHash) {
        String sql = "UPDATE users SET password_hash = ? WHERE id = ?";
        jdbcTemplate.update(sql, newPasswordHash, userId);
    }

    public void updateActiveStatus(long userId, boolean active) {
        String sql = "UPDATE users SET active = ? WHERE id = ?";
        jdbcTemplate.update(sql, active, userId);
    }
}
