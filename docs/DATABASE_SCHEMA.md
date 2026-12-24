# Finora — PostgreSQL Database Schema & ERD

| Property | Value |
| --- | --- |
| Database | PostgreSQL 16 |
| Migration Tool | Flyway (`V1__init_schema.sql`) |
| Primary Keys | `UUID` (`gen_random_uuid()`) |
| Monetary Precision | `NUMERIC(19, 4)` for amounts/balances, `NUMERIC(19, 8)` for exchange rates |
| Timestamps | `TIMESTAMPTZ` (UTC stored, formatted in user's timezone on frontend) |

---

## 1. Entity-Relationship Diagram (ERD)

```mermaid
erDiagram
    CURRENCIES ||--o{ USERS : "base_currency"
    CURRENCIES ||--o{ ACCOUNTS : "currency"
    CURRENCIES ||--o{ SAVINGS_GOALS : "currency"
    CURRENCIES ||--o{ BUDGETS : "currency"

    USERS ||--o{ REFRESH_TOKENS : "has"
    USERS ||--o{ ACCOUNTS : "owns"
    USERS ||--o{ CATEGORIES : "owns"
    USERS ||--o{ TRANSACTIONS : "owns"
    USERS ||--o{ TRANSFERS : "owns"
    USERS ||--o{ BUDGETS : "owns"
    USERS ||--o{ SAVINGS_GOALS : "owns"
    USERS ||--o{ RECURRING_RULES : "owns"
    USERS ||--o{ NOTIFICATIONS : "receives"
    USERS ||--|| NOTIFICATION_PREFERENCES : "configures"
    USERS ||--o{ AUDIT_LOGS : "generates"

    ACCOUNTS ||--o{ TRANSACTIONS : "has"
    CATEGORIES ||--o{ TRANSACTIONS : "classifies"
    TRANSFERS ||--o{ TRANSACTIONS : "creates_pair"
    TRANSACTIONS ||--o{ RECEIPTS : "attaches"

    BUDGETS ||--o{ BUDGET_CATEGORIES : "allocates"
    CATEGORIES ||--o{ BUDGET_CATEGORIES : "tracked_in"
    BUDGETS ||--o{ BUDGET_ALERT_LOGS : "triggers"

    SAVINGS_GOALS ||--o{ SAVINGS_CONTRIBUTIONS : "funded_by"
    ACCOUNTS ||--o{ SAVINGS_CONTRIBUTIONS : "sources"
    SAVINGS_CONTRIBUTIONS ||--o| TRANSACTIONS : "allocates_via"

    RECURRING_RULES ||--o{ RECURRING_EXECUTIONS : "executes"
    RECURRING_EXECUTIONS ||--o| TRANSACTIONS : "generates"
```

---

## 2. Key Integrity & Business Rule Enforcement

| Business Rule | Database Enforcement |
| --- | --- |
| **BR-01 / BR-19 (Data Isolation)** | Every financial table has `user_id UUID NOT NULL REFERENCES users(id)` plus composite indexes leading with `user_id`. |
| **BR-02 (Positive Amounts)** | `CHECK (amount > 0)` on `transactions`, `transfers`, `savings_contributions`, `recurring_rules`, and `budgets`. |
| **BR-05 (Atomic Transfers)** | `transfers` enforces `CHECK (source_account_id <> destination_account_id)` and links to paired `TRANSFER_OUT` / `TRANSFER_IN` rows in `transactions`. |
| **BR-07 (Historical FX)** | `transactions` stores `base_currency_code`, `exchange_rate_to_base`, and `base_amount` at write time. |
| **BR-12 (No Duplicate Budget Alerts)** | Unique index on `budget_alert_logs (budget_id, COALESCE(budget_category_id, '00000000-0000-0000-0000-000000000000'), threshold_percent, period_start)`. |
| **BR-15 (Recurring Idempotency)** | `UNIQUE (recurring_rule_id, scheduled_date)` on `recurring_executions`. |
| **BR-17 (Auditable Deletion)** | Soft delete via `deleted_at TIMESTAMPTZ` on `transactions`, `transfers`, and `savings_contributions`, paired with immutable `audit_logs`. |
| **BR-21 (Concurrent Updates)** | `version BIGINT NOT NULL DEFAULT 0` on `accounts` and `savings_goals`, plus `SELECT ... FOR UPDATE` in financial mutations. |

---

## 3. Flyway Baseline SQL (`V1__init_schema.sql`)

```sql
-- ============================================================
-- Finora MVP 1.0 — Initial PostgreSQL Schema (Flyway V1)
-- ============================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ------------------------------------------------------------
-- 1. Currencies & Exchange Rates (ISO 4217)
-- ------------------------------------------------------------
CREATE TABLE currencies (
    code                CHAR(3) PRIMARY KEY,
    name                VARCHAR(64) NOT NULL,
    symbol              VARCHAR(8)  NOT NULL,
    minor_unit_digits   SMALLINT    NOT NULL CHECK (minor_unit_digits BETWEEN 0 AND 4),
    is_active           BOOLEAN     NOT NULL DEFAULT TRUE
);

INSERT INTO currencies (code, name, symbol, minor_unit_digits) VALUES
    ('USD', 'US Dollar',      '$',  2),
    ('KHR', 'Cambodian Riel', '៛',  2),
    ('THB', 'Thai Baht',      '฿',  2),
    ('EUR', 'Euro',           '€',  2),
    ('JPY', 'Japanese Yen',   '¥',  0);

CREATE TABLE exchange_rates (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    from_currency       CHAR(3)        NOT NULL REFERENCES currencies(code),
    to_currency         CHAR(3)        NOT NULL REFERENCES currencies(code),
    rate                NUMERIC(19, 8) NOT NULL CHECK (rate > 0),
    rate_date           DATE           NOT NULL,
    source              VARCHAR(32)    NOT NULL DEFAULT 'SYSTEM', -- SYSTEM, MANUAL
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_exchange_rates_pair_date UNIQUE (from_currency, to_currency, rate_date, source)
);

CREATE INDEX idx_exchange_rates_lookup ON exchange_rates (from_currency, to_currency, rate_date DESC);

-- ------------------------------------------------------------
-- 2. Users, Sessions & Password Resets
-- ------------------------------------------------------------
CREATE TABLE users (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name           VARCHAR(120) NOT NULL,
    email               VARCHAR(255) NOT NULL,
    password_hash       VARCHAR(255) NOT NULL,
    profile_image_url   VARCHAR(512),
    preferred_language  VARCHAR(10)  NOT NULL DEFAULT 'en',
    timezone            VARCHAR(64)  NOT NULL DEFAULT 'UTC',
    base_currency_code  CHAR(3)      NOT NULL DEFAULT 'USD' REFERENCES currencies(code),
    date_format         VARCHAR(20)  NOT NULL DEFAULT 'YYYY-MM-DD',
    number_format       VARCHAR(20)  NOT NULL DEFAULT '1,234.56',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DEACTIVATED')),
    deactivated_at      TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));

CREATE TABLE refresh_tokens (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash          VARCHAR(128) NOT NULL UNIQUE,
    expires_at          TIMESTAMPTZ  NOT NULL,
    revoked_at          TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

CREATE TABLE password_reset_tokens (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash          VARCHAR(128) NOT NULL UNIQUE,
    expires_at          TIMESTAMPTZ  NOT NULL,
    used_at             TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- ------------------------------------------------------------
-- 3. Financial Accounts
-- ------------------------------------------------------------
CREATE TABLE accounts (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID           NOT NULL REFERENCES users(id),
    name                VARCHAR(100)   NOT NULL,
    type                VARCHAR(20)    NOT NULL CHECK (type IN ('CASH', 'BANK', 'EWALLET', 'CREDIT_CARD')),
    currency_code       CHAR(3)        NOT NULL REFERENCES currencies(code),
    opening_balance     NUMERIC(19, 4) NOT NULL DEFAULT 0,
    current_balance     NUMERIC(19, 4) NOT NULL DEFAULT 0,
    allow_overdraft     BOOLEAN        NOT NULL DEFAULT FALSE,
    credit_limit        NUMERIC(19, 4) CHECK (credit_limit IS NULL OR credit_limit >= 0),
    is_archived         BOOLEAN        NOT NULL DEFAULT FALSE,
    archived_at         TIMESTAMPTZ,
    version             BIGINT         NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_accounts_user_active ON accounts (user_id, is_archived);

-- ------------------------------------------------------------
-- 4. Categories (Default + Custom)
-- ------------------------------------------------------------
CREATE TABLE categories (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id),
    name                VARCHAR(80)  NOT NULL,
    type                VARCHAR(16)  NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    icon                VARCHAR(64)  NOT NULL DEFAULT 'tag',
    color               VARCHAR(16)  NOT NULL DEFAULT '#64748B',
    is_default          BOOLEAN      NOT NULL DEFAULT FALSE,
    is_archived         BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_categories_user_type_name
    ON categories (user_id, type, LOWER(name))
    WHERE is_archived = FALSE;

CREATE INDEX idx_categories_user_type ON categories (user_id, type, is_archived);

-- ------------------------------------------------------------
-- 5. Transfers (Atomic Cross-Account Money Movement)
-- ------------------------------------------------------------
CREATE TABLE transfers (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                   UUID           NOT NULL REFERENCES users(id),
    source_account_id         UUID           NOT NULL REFERENCES accounts(id),
    destination_account_id    UUID           NOT NULL REFERENCES accounts(id),
    source_amount             NUMERIC(19, 4) NOT NULL CHECK (source_amount > 0),
    source_currency_code      CHAR(3)        NOT NULL REFERENCES currencies(code),
    destination_amount        NUMERIC(19, 4) NOT NULL CHECK (destination_amount > 0),
    destination_currency_code CHAR(3)        NOT NULL REFERENCES currencies(code),
    exchange_rate             NUMERIC(19, 8) NOT NULL DEFAULT 1 CHECK (exchange_rate > 0),
    transfer_date             DATE           NOT NULL,
    description               VARCHAR(500),
    deleted_at                TIMESTAMPTZ,
    created_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_transfers_distinct_accounts CHECK (source_account_id <> destination_account_id)
);

CREATE INDEX idx_transfers_user_date ON transfers (user_id, transfer_date DESC) WHERE deleted_at IS NULL;

-- ------------------------------------------------------------
-- 6. Savings Goals & Contributions
-- ------------------------------------------------------------
CREATE TABLE savings_goals (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID           NOT NULL REFERENCES users(id),
    name                VARCHAR(120)   NOT NULL,
    target_amount       NUMERIC(19, 4) NOT NULL CHECK (target_amount > 0),
    current_amount      NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (current_amount >= 0),
    currency_code       CHAR(3)        NOT NULL REFERENCES currencies(code),
    deadline            DATE,
    description         VARCHAR(500),
    status              VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'COMPLETED', 'CANCELLED')),
    completed_at        TIMESTAMPTZ,
    version             BIGINT         NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_savings_goals_user_status ON savings_goals (user_id, status);

CREATE TABLE savings_contributions (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id              UUID           NOT NULL REFERENCES users(id),
    savings_goal_id      UUID           NOT NULL REFERENCES savings_goals(id),
    source_account_id    UUID           NOT NULL REFERENCES accounts(id),
    amount               NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    source_currency_code CHAR(3)        NOT NULL REFERENCES currencies(code),
    goal_currency_code   CHAR(3)        NOT NULL REFERENCES currencies(code),
    exchange_rate        NUMERIC(19, 8) NOT NULL DEFAULT 1 CHECK (exchange_rate > 0),
    converted_amount     NUMERIC(19, 4) NOT NULL CHECK (converted_amount > 0),
    contribution_date    DATE           NOT NULL,
    note                 VARCHAR(500),
    deleted_at           TIMESTAMPTZ,
    created_at           TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_savings_contributions_goal ON savings_contributions (user_id, savings_goal_id, contribution_date DESC)
    WHERE deleted_at IS NULL;

-- ------------------------------------------------------------
-- 7. Recurring Rules & Executions
-- ------------------------------------------------------------
CREATE TABLE recurring_rules (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                UUID           NOT NULL REFERENCES users(id),
    account_id             UUID           NOT NULL REFERENCES accounts(id),
    destination_account_id UUID           REFERENCES accounts(id),
    category_id            UUID           REFERENCES categories(id),
    type                   VARCHAR(16)    NOT NULL CHECK (type IN ('INCOME', 'EXPENSE', 'TRANSFER')),
    amount                 NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    currency_code          CHAR(3)        NOT NULL REFERENCES currencies(code),
    description            VARCHAR(500),
    frequency              VARCHAR(16)    NOT NULL CHECK (frequency IN ('DAILY', 'WEEKLY', 'MONTHLY', 'YEARLY')),
    anchor_day             SMALLINT       CHECK (anchor_day BETWEEN 1 AND 31),
    start_date             DATE           NOT NULL,
    end_date               DATE,
    next_execution_date    DATE           NOT NULL,
    status                 VARCHAR(16)    NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PAUSED', 'COMPLETED')),
    reminder_days_before   SMALLINT       NOT NULL DEFAULT 0 CHECK (reminder_days_before >= 0),
    version                BIGINT         NOT NULL DEFAULT 0,
    created_at             TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_recurring_rules_due ON recurring_rules (status, next_execution_date)
    WHERE status = 'ACTIVE';

CREATE TABLE recurring_executions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id),
    recurring_rule_id   UUID         NOT NULL REFERENCES recurring_rules(id),
    scheduled_date      DATE         NOT NULL,
    status              VARCHAR(16)  NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
    error_message       TEXT,
    retry_count         SMALLINT     NOT NULL DEFAULT 0,
    executed_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_recurring_rule_occurrence UNIQUE (recurring_rule_id, scheduled_date)
);

-- ------------------------------------------------------------
-- 8. Transactions & Receipts (Core Financial Ledger)
-- ------------------------------------------------------------
CREATE TABLE transactions (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID           NOT NULL REFERENCES users(id),
    account_id              UUID           NOT NULL REFERENCES accounts(id),
    category_id             UUID           REFERENCES categories(id),
    transfer_id             UUID           REFERENCES transfers(id),
    savings_contribution_id UUID           REFERENCES savings_contributions(id),
    recurring_execution_id  UUID           REFERENCES recurring_executions(id),
    type                    VARCHAR(24)    NOT NULL CHECK (type IN (
                                'INCOME', 'EXPENSE', 'TRANSFER_OUT', 'TRANSFER_IN', 'SAVINGS_CONTRIBUTION'
                            )),
    amount                  NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    currency_code           CHAR(3)        NOT NULL REFERENCES currencies(code),
    base_currency_code      CHAR(3)        NOT NULL REFERENCES currencies(code),
    exchange_rate_to_base   NUMERIC(19, 8) NOT NULL DEFAULT 1 CHECK (exchange_rate_to_base > 0),
    base_amount             NUMERIC(19, 4) NOT NULL CHECK (base_amount > 0),
    transaction_date        DATE           NOT NULL,
    description             VARCHAR(500),
    deleted_at              TIMESTAMPTZ,
    created_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_tx_category_required CHECK (
        (type IN ('INCOME', 'EXPENSE') AND category_id IS NOT NULL)
        OR (type NOT IN ('INCOME', 'EXPENSE'))
    )
);

CREATE INDEX idx_tx_user_date_created
    ON transactions (user_id, transaction_date DESC, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_tx_user_account_date
    ON transactions (user_id, account_id, transaction_date DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_tx_user_category_date
    ON transactions (user_id, category_id, transaction_date DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_tx_user_type_date
    ON transactions (user_id, type, transaction_date DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE receipts (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id),
    transaction_id      UUID         NOT NULL REFERENCES transactions(id),
    storage_key         VARCHAR(512) NOT NULL UNIQUE,
    original_filename   VARCHAR(255) NOT NULL,
    content_type        VARCHAR(120) NOT NULL,
    file_size_bytes     BIGINT       NOT NULL CHECK (file_size_bytes > 0),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_receipts_tx ON receipts (user_id, transaction_id);

-- ------------------------------------------------------------
-- 9. Budgets, Category Limits & Threshold Alert Tracking
-- ------------------------------------------------------------
CREATE TABLE budgets (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID           NOT NULL REFERENCES users(id),
    name                VARCHAR(120)   NOT NULL,
    period_type         VARCHAR(16)    NOT NULL CHECK (period_type IN ('WEEKLY', 'MONTHLY', 'YEARLY', 'CUSTOM')),
    start_date          DATE           NOT NULL,
    end_date            DATE           NOT NULL,
    total_amount        NUMERIC(19, 4) NOT NULL CHECK (total_amount > 0),
    currency_code       CHAR(3)        NOT NULL REFERENCES currencies(code),
    is_archived         BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_budget_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_budgets_user_period ON budgets (user_id, start_date, end_date) WHERE is_archived = FALSE;

CREATE TABLE budget_categories (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id           UUID           NOT NULL REFERENCES budgets(id) ON DELETE CASCADE,
    category_id         UUID           NOT NULL REFERENCES categories(id),
    allocated_amount    NUMERIC(19, 4) NOT NULL CHECK (allocated_amount > 0),
    CONSTRAINT uq_budget_category UNIQUE (budget_id, category_id)
);

CREATE TABLE budget_alert_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID        NOT NULL REFERENCES users(id),
    budget_id           UUID        NOT NULL REFERENCES budgets(id) ON DELETE CASCADE,
    budget_category_id  UUID        REFERENCES budget_categories(id) ON DELETE CASCADE,
    threshold_percent   SMALLINT    NOT NULL CHECK (threshold_percent IN (80, 100)),
    period_start        DATE        NOT NULL,
    period_end          DATE        NOT NULL,
    triggered_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_budget_alert_once_per_period
    ON budget_alert_logs (
        budget_id,
        COALESCE(budget_category_id, '00000000-0000-0000-0000-000000000000'::uuid),
        threshold_percent,
        period_start
    );

-- ------------------------------------------------------------
-- 10. Notifications & Preferences
-- ------------------------------------------------------------
CREATE TABLE notifications (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id),
    type                VARCHAR(32)  NOT NULL CHECK (type IN (
                            'BUDGET_80', 'BUDGET_100', 'RECURRING_REMINDER', 'RECURRING_FAILED', 'SAVINGS_COMPLETED'
                        )),
    title               VARCHAR(160) NOT NULL,
    message             TEXT         NOT NULL,
    reference_type      VARCHAR(32),
    reference_id        UUID,
    is_read             BOOLEAN      NOT NULL DEFAULT FALSE,
    read_at             TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_user_unread ON notifications (user_id, is_read, created_at DESC);

CREATE TABLE notification_preferences (
    user_id                     UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    budget_alerts_enabled       BOOLEAN     NOT NULL DEFAULT TRUE,
    recurring_reminders_enabled BOOLEAN     NOT NULL DEFAULT TRUE,
    savings_alerts_enabled      BOOLEAN     NOT NULL DEFAULT TRUE,
    email_notifications_enabled BOOLEAN     NOT NULL DEFAULT FALSE,
    updated_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ------------------------------------------------------------
-- 11. Audit Logs & ShedLock
-- ------------------------------------------------------------
CREATE TABLE audit_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID        NOT NULL REFERENCES users(id),
    entity_type         VARCHAR(40) NOT NULL,
    entity_id           UUID        NOT NULL,
    action              VARCHAR(32) NOT NULL,
    before_state        JSONB,
    after_state         JSONB,
    ip_address          VARCHAR(64),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_user_time ON audit_logs (user_id, created_at DESC);

CREATE TABLE shedlock (
    name                VARCHAR(64)  PRIMARY KEY,
    lock_until          TIMESTAMP    NOT NULL,
    locked_at           TIMESTAMP    NOT NULL,
    locked_by           VARCHAR(255) NOT NULL
);
```
