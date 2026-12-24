-- ============================================================
-- Finora V2 — Add User Roles for System Administration (SRS §3.2)
-- ============================================================

ALTER TABLE users
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER'
        CHECK (role IN ('USER', 'ADMIN'));

CREATE INDEX idx_users_role_status ON users (role, status);
