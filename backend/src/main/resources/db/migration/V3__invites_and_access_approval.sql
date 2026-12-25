-- ============================================================
-- Finora V3 — Invite Links & Access Request Approval Queue
-- ============================================================

-- Expand user status constraint to support PENDING and REJECTED access requests
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_status_check;

ALTER TABLE users
    ADD CONSTRAINT users_status_check
        CHECK (status IN ('ACTIVE', 'PENDING', 'REJECTED', 'DEACTIVATED'));

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS request_note VARCHAR(300);

-- Admin-generated single-use invite tokens (hashed at rest with SHA-256)
CREATE TABLE user_invites (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    token_hash      VARCHAR(128) NOT NULL UNIQUE,
    email           VARCHAR(255),
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    note            VARCHAR(255),
    created_by      UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    used_by         UUID         REFERENCES users(id) ON DELETE SET NULL,
    expires_at      TIMESTAMPTZ  NOT NULL,
    used_at         TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_user_invites_created_at ON user_invites (created_at DESC);
