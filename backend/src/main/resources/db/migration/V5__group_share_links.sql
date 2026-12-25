-- ============================================================
-- Finora V5 — Read-Only Guest Shareable View Links for Groups
-- ============================================================

ALTER TABLE fn_groups
    ADD COLUMN IF NOT EXISTS share_token VARCHAR(128) UNIQUE,
    ADD COLUMN IF NOT EXISTS share_enabled_at TIMESTAMPTZ;
