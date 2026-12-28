-- TeaWorks Seed Data
-- Default credentials for local testing:
--   Staff:   manager / manager123, supervisor / super123, clerk / clerk123
--   Plucker: P1004 / 1004, P1011 / 1011, P1019 / 1019

USE teaworks;

-- 1. Users
INSERT IGNORE INTO users (username, full_name, role, password_hash) VALUES
('manager',    'Arjun Nair',     'MANAGER',    'PqLm40trF9pA6e+081nnog==:dA+h63J5vnXVV6HFW1+XnYzF88mm8GT+JnNw3OEI5ek='),
('supervisor', 'Ravi Kumar',     'SUPERVISOR', '1/YryWGNPtOzcn/QlDmpvw==:V/+IbvrLKzpcv59oh/FDSdnrRfCDG5dEqy4ACE5wJR0='),
('clerk',      'Meera Iyer',     'CLERK',      'ZfBbDmqVWwXraWTzJmISsA==:6cCQ2+EhHpMo4mki0iK2r6IdNk6/5zV6fDz5QoLGGNM='),
('P1004',      'Lakshmi M',      'PLUCKER',    'XB8Zp2N9Uw9eUMS3JtpXRg==:tsY4OIsI7t/YPjjXPfaHVXEqJ2v3m1bn3KU8RJ8l5xQ='),
('P1011',      'Kavitha R',      'PLUCKER',    '2e2g1GIKZ0CVigyDXEDUEQ==:bN6IWUNwAirDKqpWBrXeoMT1vb69hd5StWQW4DnkGpY='),
('P1019',      'Selvi K',        'PLUCKER',    '1DTfpSMyJqoMKScjJbA6lQ==:kgefnxxSa/nNfO1X9FN+y3WE3VAGeznA+HaGK29vwrs=');

-- 2. Plucker Groups
INSERT IGNORE INTO plucker_groups (group_code, name, division) VALUES
('G1', 'Group 1 - North', 'North'),
('G2', 'Group 2 - North', 'North'),
('G3', 'Group 3 - North', 'North');

-- 3. Baskets
INSERT IGNORE INTO baskets (basket_type, tare_weight_kg) VALUES
('STANDARD_CANE', 1.20),
('LARGE_POLY',    1.50);

-- 4. Pluckers
INSERT IGNORE INTO pluckers (plucker_code, user_id, full_name, group_id, default_basket_id, join_date)
SELECT 'P1004', u.id, 'Lakshmi M', g.id, b.id, '2024-03-15'
FROM users u, plucker_groups g, baskets b
WHERE u.username = 'P1004' AND g.group_code = 'G1' AND b.basket_type = 'STANDARD_CANE';

INSERT IGNORE INTO pluckers (plucker_code, user_id, full_name, group_id, default_basket_id, join_date)
SELECT 'P1011', u.id, 'Kavitha R', g.id, b.id, '2024-06-01'
FROM users u, plucker_groups g, baskets b
WHERE u.username = 'P1011' AND g.group_code = 'G2' AND b.basket_type = 'STANDARD_CANE';

INSERT IGNORE INTO pluckers (plucker_code, user_id, full_name, group_id, default_basket_id, join_date)
SELECT 'P1019', u.id, 'Selvi K', g.id, b.id, '2025-01-10'
FROM users u, plucker_groups g, baskets b
WHERE u.username = 'P1019' AND g.group_code = 'G3' AND b.basket_type = 'STANDARD_CANE';

-- 5. Fields
INSERT IGNORE INTO fields (field_code, division, area_hectares, yield_category, plucking_cycle_days, last_plucked_date) VALUES
('F12', 'North', 4.00, 'HIGH',   7, '2026-12-03'),
('F07', 'North', 3.50, 'MEDIUM', 7, '2026-12-01'),
('F03', 'North', 2.80, 'LOW',    7, '2026-12-02');

-- 6. Seasons
INSERT IGNORE INTO seasons (id, name, season_type, start_date, end_date) VALUES
(1, 'Spring-Monsoon Normal 2026', 'NORMAL', '2026-04-01', '2026-09-30'),
(2, 'Winter Peak 2026',           'PEAK',   '2026-10-01', '2026-12-31'),
(3, 'Dry Lean 2027',              'LEAN',   '2027-01-01', '2027-03-31');

-- 7. Rate Cards (including Dec 11 base rate change)
INSERT IGNORE INTO rate_cards (id, season_type, daily_target_kg, base_rate_per_day, incentive_per_kg, season_bonus_pct, valid_from, valid_to) VALUES
(1, 'PEAK',   25.00, 250.00, 6.00, 10.00, '2026-04-01', '2026-12-10'),
(2, 'PEAK',   25.00, 275.00, 6.00, 10.00, '2026-12-11', NULL),
(3, 'NORMAL', 22.00, 250.00, 5.00,  0.00, '2026-04-01', '2026-12-10'),
(4, 'NORMAL', 22.00, 275.00, 5.00,  0.00, '2026-12-11', NULL),
(5, 'LEAN',   18.00, 250.00, 4.00,  0.00, '2026-04-01', '2026-12-10'),
(6, 'LEAN',   18.00, 275.00, 4.00,  0.00, '2026-12-11', NULL);

-- 8. Default Configurable Settings
INSERT IGNORE INTO settings (setting_key, setting_value, description) VALUES
('wet_leaf_pct',         '5.00',   'Default rainy-day wet-leaf deduction (%)'),
('max_gross_kg',         '30.00',  'Maximum allowed gross weight per basket (kg)'),
('min_wage_per_day',     '232.00', 'Minimum daily wage floor (Rs per day present)'),
('made_tea_pct',         '22.00',  'Estimated made tea conversion from green leaf (%)'),
('default_cycle_days',   '7',      'Default plucking cycle in days'),
('failed_login_limit',   '3',      'Failed login attempts before account lock'),
('week_start_day',       'MONDAY', 'Start day of the 6-day payroll week'),
('default_rounds',       '3',      'Default plucking rounds per day'),
('recheck_window_days',  '2',      'Days after weighment within which a re-check can be raised');

-- 9. Default Wage Rule Chain Order (MINIMUM_WAGE always runs last)
INSERT IGNORE INTO wage_rule_order (rule_code, execution_order, enabled) VALUES
('BASE',         1, TRUE),
('INCENTIVE',    2, TRUE),
('SEASON',       3, TRUE),
('ADJUSTMENT',   4, TRUE),
('DEDUCTION',    5, TRUE),
('MINIMUM_WAGE', 6, TRUE);

-- 10. Sample Active Advance (for P1019, matches Acceptance Example 6)
INSERT IGNORE INTO advances (id, plucker_id, amount, date_given, weekly_instalment, balance, status)
SELECT 1, id, 1000.00, '2026-11-15', 200.00, 1000.00, 'ACTIVE'
FROM pluckers
WHERE plucker_code = 'P1019';
