-- TeaWorks MySQL 8.0 Schema
-- Creates the teaworks database and all normalized tables with PKs, FKs, and constraints.

CREATE DATABASE IF NOT EXISTS teaworks
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE teaworks;

-- 1. Users (staff login via username; pluckers login via plucker_code)
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    role ENUM('MANAGER', 'SUPERVISOR', 'CLERK', 'PLUCKER') NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    failed_attempts INT NOT NULL DEFAULT 0,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. Plucker Groups
CREATE TABLE IF NOT EXISTS plucker_groups (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_code VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    division VARCHAR(50) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

-- 3. Baskets (tare weights)
CREATE TABLE IF NOT EXISTS baskets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    basket_type VARCHAR(50) NOT NULL UNIQUE,
    tare_weight_kg DECIMAL(6,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_basket_tare CHECK (tare_weight_kg > 0)
) ENGINE=InnoDB;

-- 4. Pluckers
CREATE TABLE IF NOT EXISTS pluckers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plucker_code VARCHAR(20) NOT NULL UNIQUE,
    user_id BIGINT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    group_id BIGINT NOT NULL,
    default_basket_id BIGINT NOT NULL,
    join_date DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_plucker_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_plucker_group FOREIGN KEY (group_id) REFERENCES plucker_groups(id),
    CONSTRAINT fk_plucker_basket FOREIGN KEY (default_basket_id) REFERENCES baskets(id)
) ENGINE=InnoDB;

-- 5. Fields
CREATE TABLE IF NOT EXISTS fields (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    field_code VARCHAR(20) NOT NULL UNIQUE,
    division VARCHAR(50) NOT NULL,
    area_hectares DECIMAL(8,2) NOT NULL,
    yield_category ENUM('HIGH', 'MEDIUM', 'LOW') NOT NULL,
    plucking_cycle_days INT NOT NULL DEFAULT 7,
    last_plucked_date DATE NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_field_area CHECK (area_hectares > 0),
    CONSTRAINT chk_field_cycle CHECK (plucking_cycle_days > 0)
) ENGINE=InnoDB;

-- 6. Seasons
CREATE TABLE IF NOT EXISTS seasons (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    season_type ENUM('PEAK', 'NORMAL', 'LEAN') NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    CONSTRAINT chk_season_dates CHECK (end_date >= start_date)
) ENGINE=InnoDB;

-- 7. Rate Cards (historical rates preserved via valid_from / valid_to)
CREATE TABLE IF NOT EXISTS rate_cards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    season_type ENUM('PEAK', 'NORMAL', 'LEAN') NOT NULL,
    daily_target_kg DECIMAL(8,2) NOT NULL,
    base_rate_per_day DECIMAL(10,2) NOT NULL,
    incentive_per_kg DECIMAL(10,2) NOT NULL,
    season_bonus_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    valid_from DATE NOT NULL,
    valid_to DATE NULL,
    CONSTRAINT chk_rate_target CHECK (daily_target_kg > 0),
    CONSTRAINT chk_rate_base CHECK (base_rate_per_day >= 0),
    CONSTRAINT chk_rate_incentive CHECK (incentive_per_kg >= 0),
    CONSTRAINT chk_rate_bonus CHECK (season_bonus_pct >= 0),
    CONSTRAINT chk_rate_dates CHECK (valid_to IS NULL OR valid_to >= valid_from)
) ENGINE=InnoDB;

-- 8. Configurable System Settings
CREATE TABLE IF NOT EXISTS settings (
    setting_key VARCHAR(60) PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL,
    description VARCHAR(255) NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 9. Configurable Wage Rule Execution Order
CREATE TABLE IF NOT EXISTS wage_rule_order (
    rule_code VARCHAR(30) PRIMARY KEY,
    execution_order INT NOT NULL UNIQUE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

-- 10. Work Days (opened and closed per division & date)
CREATE TABLE IF NOT EXISTS work_days (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_date DATE NOT NULL,
    division VARCHAR(50) NOT NULL,
    wet_leaf_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    total_rounds INT NOT NULL DEFAULT 3,
    closed BOOLEAN NOT NULL DEFAULT FALSE,
    opened_by BIGINT NOT NULL,
    closed_by BIGINT NULL,
    closed_at TIMESTAMP NULL,
    CONSTRAINT uq_work_day UNIQUE (work_date, division),
    CONSTRAINT chk_wet_leaf_pct CHECK (wet_leaf_pct >= 0 AND wet_leaf_pct <= 100),
    CONSTRAINT chk_total_rounds CHECK (total_rounds > 0),
    CONSTRAINT fk_workday_opened_by FOREIGN KEY (opened_by) REFERENCES users(id),
    CONSTRAINT fk_workday_closed_by FOREIGN KEY (closed_by) REFERENCES users(id)
) ENGINE=InnoDB;

-- 11. Attendance (one entry per plucker per date)
CREATE TABLE IF NOT EXISTS attendance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_date DATE NOT NULL,
    plucker_id BIGINT NOT NULL,
    status ENUM('PRESENT', 'ABSENT', 'HALF_DAY', 'LEAVE') NOT NULL DEFAULT 'PRESENT',
    marked_by BIGINT NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_attendance_plucker_date UNIQUE (work_date, plucker_id),
    CONSTRAINT fk_attendance_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id),
    CONSTRAINT fk_attendance_marked_by FOREIGN KEY (marked_by) REFERENCES users(id)
) ENGINE=InnoDB;

-- 12. Field Assignments (one field per plucker per date)
CREATE TABLE IF NOT EXISTS field_assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_date DATE NOT NULL,
    group_id BIGINT NOT NULL,
    plucker_id BIGINT NOT NULL,
    field_id BIGINT NOT NULL,
    assigned_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_assignment_plucker_date UNIQUE (work_date, plucker_id),
    CONSTRAINT fk_assign_group FOREIGN KEY (group_id) REFERENCES plucker_groups(id),
    CONSTRAINT fk_assign_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id),
    CONSTRAINT fk_assign_field FOREIGN KEY (field_id) REFERENCES fields(id),
    CONSTRAINT fk_assign_by FOREIGN KEY (assigned_by) REFERENCES users(id)
) ENGINE=InnoDB;

-- 13. Weighments
CREATE TABLE IF NOT EXISTS weighments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_date DATE NOT NULL,
    round_no INT NOT NULL,
    plucker_id BIGINT NOT NULL,
    field_id BIGINT NOT NULL,
    basket_id BIGINT NOT NULL,
    gross_kg DECIMAL(8,2) NOT NULL,
    tare_kg DECIMAL(6,2) NOT NULL,
    wet_leaf_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    wet_leaf_kg DECIMAL(8,2) NOT NULL DEFAULT 0.00,
    rejected_kg DECIMAL(8,2) NOT NULL DEFAULT 0.00,
    rejection_reason VARCHAR(255) NULL,
    net_kg DECIMAL(8,2) NOT NULL,
    entered_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_weigh_round CHECK (round_no > 0),
    CONSTRAINT chk_weigh_gross CHECK (gross_kg > 0),
    CONSTRAINT chk_weigh_tare CHECK (tare_kg >= 0),
    CONSTRAINT chk_weigh_rejected CHECK (rejected_kg >= 0),
    CONSTRAINT chk_weigh_net CHECK (net_kg >= 0),
    CONSTRAINT fk_weigh_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id),
    CONSTRAINT fk_weigh_field FOREIGN KEY (field_id) REFERENCES fields(id),
    CONSTRAINT fk_weigh_basket FOREIGN KEY (basket_id) REFERENCES baskets(id),
    CONSTRAINT fk_weigh_entered_by FOREIGN KEY (entered_by) REFERENCES users(id)
) ENGINE=InnoDB;

-- 14. Re-check Requests (at most one per weighment)
CREATE TABLE IF NOT EXISTS recheck_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_code VARCHAR(20) NOT NULL UNIQUE,
    weighment_id BIGINT NOT NULL UNIQUE,
    plucker_id BIGINT NOT NULL,
    reason VARCHAR(255) NOT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED', 'COMPLETED') NOT NULL DEFAULT 'PENDING',
    reviewed_by BIGINT NULL,
    review_note VARCHAR(255) NULL,
    reviewed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_recheck_weighment FOREIGN KEY (weighment_id) REFERENCES weighments(id),
    CONSTRAINT fk_recheck_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id),
    CONSTRAINT fk_recheck_reviewer FOREIGN KEY (reviewed_by) REFERENCES users(id)
) ENGINE=InnoDB;

-- 15. Advances
CREATE TABLE IF NOT EXISTS advances (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plucker_id BIGINT NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    date_given DATE NOT NULL,
    weekly_instalment DECIMAL(10,2) NOT NULL,
    balance DECIMAL(10,2) NOT NULL,
    status ENUM('ACTIVE', 'CLOSED') NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_adv_amount CHECK (amount > 0),
    CONSTRAINT chk_adv_instalment CHECK (weekly_instalment > 0),
    CONSTRAINT chk_adv_balance CHECK (balance >= 0),
    CONSTRAINT fk_adv_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id)
) ENGINE=InnoDB;

-- 16. Wage Slips (unique per plucker per week)
CREATE TABLE IF NOT EXISTS wage_slips (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plucker_id BIGINT NOT NULL,
    week_start DATE NOT NULL,
    week_end DATE NOT NULL,
    days_present DECIMAL(4,1) NOT NULL DEFAULT 0.0,
    total_net_kg DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    net_payable DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    advance_instalment_due DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    advance_recovered DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    advance_balance_after DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    status ENUM('DRAFT', 'FINALISED') NOT NULL DEFAULT 'DRAFT',
    generated_by BIGINT NOT NULL,
    finalised_by BIGINT NULL,
    finalised_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_slip_plucker_week UNIQUE (plucker_id, week_start),
    CONSTRAINT chk_slip_dates CHECK (week_end >= week_start),
    CONSTRAINT fk_slip_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id),
    CONSTRAINT fk_slip_generated_by FOREIGN KEY (generated_by) REFERENCES users(id),
    CONSTRAINT fk_slip_finalised_by FOREIGN KEY (finalised_by) REFERENCES users(id)
) ENGINE=InnoDB;

-- 17. Wage Slip Lines (one itemised line per rule)
CREATE TABLE IF NOT EXISTS wage_slip_lines (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wage_slip_id BIGINT NOT NULL,
    line_order INT NOT NULL,
    rule_code VARCHAR(30) NOT NULL,
    description VARCHAR(255) NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_line_slip FOREIGN KEY (wage_slip_id) REFERENCES wage_slips(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 18. Post-finalisation Adjustments
CREATE TABLE IF NOT EXISTS adjustments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plucker_id BIGINT NOT NULL,
    recheck_request_id BIGINT NOT NULL UNIQUE,
    amount DECIMAL(10,2) NOT NULL,
    description VARCHAR(255) NOT NULL,
    applied_slip_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_adj_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id),
    CONSTRAINT fk_adj_recheck FOREIGN KEY (recheck_request_id) REFERENCES recheck_requests(id),
    CONSTRAINT fk_adj_slip FOREIGN KEY (applied_slip_id) REFERENCES wage_slips(id)
) ENGINE=InnoDB;

-- 19. Read-only Audit Log
CREATE TABLE IF NOT EXISTS audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    action_type ENUM(
        'CREATE',
        'UPDATE',
        'CORRECTION',
        'LEAF_REJECTION',
        'ADJUSTMENT',
        'FINALISE',
        'LOGIN',
        'ACCOUNT_LOCK'
    ) NOT NULL,
    entity_name VARCHAR(50) NOT NULL,
    entity_id VARCHAR(50) NOT NULL,
    plucker_id BIGINT NULL,
    old_value TEXT NULL,
    new_value TEXT NULL,
    performed_by BIGINT NULL,
    reason VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_plucker FOREIGN KEY (plucker_id) REFERENCES pluckers(id),
    CONSTRAINT fk_audit_user FOREIGN KEY (performed_by) REFERENCES users(id)
) ENGINE=InnoDB;
