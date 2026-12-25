-- ============================================================
-- Finora V4 — Group Expense Sharing (Groups, Members/Guests,
-- Invitations, Expenses, Splits, Settlements & Audit Trails)
-- ============================================================

-- 1. Groups
CREATE TABLE fn_groups (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(150) NOT NULL,
    description     TEXT,
    currency_code   CHAR(3)      NOT NULL REFERENCES currencies(code),
    start_date      DATE,
    end_date        DATE,
    created_by      UUID         NOT NULL REFERENCES users(id),
    status          VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    archived_at     TIMESTAMPTZ,
    CONSTRAINT chk_fn_groups_dates CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date)
);

CREATE INDEX idx_fn_groups_status ON fn_groups (status, created_at DESC);

-- 2. Group Members (Registered Users & Guests share one identity model)
CREATE TABLE fn_group_members (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id            UUID         NOT NULL REFERENCES fn_groups(id) ON DELETE CASCADE,
    user_id             UUID         REFERENCES users(id),
    member_type         VARCHAR(20)  NOT NULL CHECK (member_type IN ('REGISTERED', 'GUEST')),
    display_name        VARCHAR(150) NOT NULL,
    email               VARCHAR(255),
    phone               VARCHAR(50),
    notes               TEXT,
    role                VARCHAR(20)  NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    status              VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('INVITED', 'ACTIVE', 'REMOVED')),
    invited_by_user_id  UUID         REFERENCES users(id),
    claimed_at          TIMESTAMPTZ,
    joined_at           TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_fn_group_member_group_id UNIQUE (group_id, id),
    CONSTRAINT chk_fn_group_member_type_user CHECK (
        (member_type = 'REGISTERED' AND user_id IS NOT NULL)
        OR (member_type = 'GUEST' AND user_id IS NULL)
    )
);

CREATE UNIQUE INDEX uq_fn_group_registered_member
    ON fn_group_members (group_id, user_id)
    WHERE user_id IS NOT NULL AND member_type = 'REGISTERED' AND status <> 'REMOVED';

CREATE UNIQUE INDEX uq_fn_group_guest_email
    ON fn_group_members (group_id, LOWER(email))
    WHERE email IS NOT NULL AND member_type = 'GUEST' AND status <> 'REMOVED';

CREATE INDEX idx_fn_group_members_user ON fn_group_members (user_id, status);
CREATE INDEX idx_fn_group_members_group ON fn_group_members (group_id, status);

-- 3. Group Invitations (for Registered Users)
CREATE TABLE fn_group_invitations (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id            UUID         NOT NULL REFERENCES fn_groups(id) ON DELETE CASCADE,
    email               VARCHAR(255) NOT NULL,
    invited_user_id     UUID         REFERENCES users(id),
    invited_by_user_id  UUID         NOT NULL REFERENCES users(id),
    role                VARCHAR(20)  NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('ADMIN', 'MEMBER')),
    token_hash          VARCHAR(255) NOT NULL UNIQUE,
    status              VARCHAR(30)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'EXPIRED')),
    expires_at          TIMESTAMPTZ  NOT NULL,
    accepted_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fn_group_invitations_group ON fn_group_invitations (group_id, status);
CREATE INDEX idx_fn_group_invitations_email ON fn_group_invitations (LOWER(email), status);

-- 4. Shared Group Expenses
CREATE TABLE fn_group_expenses (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id            UUID           NOT NULL REFERENCES fn_groups(id) ON DELETE CASCADE,
    paid_by_member_id   UUID           NOT NULL,
    description         VARCHAR(255)   NOT NULL,
    amount              NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    currency_code       CHAR(3)        NOT NULL REFERENCES currencies(code),
    split_type          VARCHAR(20)    NOT NULL CHECK (split_type IN ('EQUAL', 'CUSTOM', 'PERCENTAGE')),
    expense_date        DATE           NOT NULL,
    category_name       VARCHAR(80),
    notes               TEXT,
    status              VARCHAR(30)    NOT NULL DEFAULT 'POSTED' CHECK (status IN ('DRAFT', 'POSTED', 'CANCELLED')),
    version             BIGINT         NOT NULL DEFAULT 0,
    created_by          UUID           NOT NULL REFERENCES users(id),
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    cancelled_at        TIMESTAMPTZ,
    CONSTRAINT fk_fn_group_expense_payer_same_group
        FOREIGN KEY (group_id, paid_by_member_id) REFERENCES fn_group_members (group_id, id)
);

CREATE INDEX idx_fn_group_expenses_group_date ON fn_group_expenses (group_id, expense_date DESC, created_at DESC);

-- 5. Expense Splits
CREATE TABLE fn_group_expense_splits (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id        UUID           NOT NULL REFERENCES fn_groups(id) ON DELETE CASCADE,
    expense_id      UUID           NOT NULL REFERENCES fn_group_expenses(id) ON DELETE CASCADE,
    member_id       UUID           NOT NULL,
    share_amount    NUMERIC(19, 4) NOT NULL CHECK (share_amount >= 0),
    percentage      NUMERIC(9, 4),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_fn_group_expense_member UNIQUE (expense_id, member_id),
    CONSTRAINT fk_fn_group_split_member_same_group
        FOREIGN KEY (group_id, member_id) REFERENCES fn_group_members (group_id, id)
);

CREATE INDEX idx_fn_group_splits_expense ON fn_group_expense_splits (expense_id);
CREATE INDEX idx_fn_group_splits_group_member ON fn_group_expense_splits (group_id, member_id);

-- 6. Manual Settlements
CREATE TABLE fn_group_settlements (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id                UUID           NOT NULL REFERENCES fn_groups(id) ON DELETE CASCADE,
    from_member_id          UUID           NOT NULL,
    to_member_id            UUID           NOT NULL,
    amount                  NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    currency_code           CHAR(3)        NOT NULL REFERENCES currencies(code),
    payment_date            DATE           NOT NULL,
    payment_method          VARCHAR(30)    CHECK (payment_method IS NULL OR payment_method IN ('CASH', 'BANK_TRANSFER', 'EWALLET', 'OTHER')),
    reference_number        VARCHAR(100),
    notes                   TEXT,
    status                  VARCHAR(30)    NOT NULL DEFAULT 'PENDING_CONFIRMATION' CHECK (
                                status IN ('PENDING_CONFIRMATION', 'CONFIRMED', 'REJECTED', 'CANCELLED')
                            ),
    recorded_by_user_id     UUID           NOT NULL REFERENCES users(id),
    confirmed_by_user_id    UUID           REFERENCES users(id),
    confirmed_at            TIMESTAMPTZ,
    created_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_fn_group_settlement_distinct CHECK (from_member_id <> to_member_id),
    CONSTRAINT fk_fn_group_settlement_from_same_group
        FOREIGN KEY (group_id, from_member_id) REFERENCES fn_group_members (group_id, id),
    CONSTRAINT fk_fn_group_settlement_to_same_group
        FOREIGN KEY (group_id, to_member_id) REFERENCES fn_group_members (group_id, id)
);

CREATE INDEX idx_fn_group_settlements_group_status ON fn_group_settlements (group_id, status, payment_date DESC);

-- 7. Settlement Audits
CREATE TABLE fn_group_settlement_audits (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    settlement_id       UUID        NOT NULL REFERENCES fn_group_settlements(id) ON DELETE CASCADE,
    previous_status     VARCHAR(30),
    new_status          VARCHAR(30) NOT NULL,
    action_by_user_id   UUID        NOT NULL REFERENCES users(id),
    reason              TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fn_group_settlement_audits_settlement ON fn_group_settlement_audits (settlement_id, created_at DESC);

-- 8. Expense Audits
CREATE TABLE fn_group_expense_audits (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id          UUID        NOT NULL REFERENCES fn_group_expenses(id) ON DELETE CASCADE,
    action              VARCHAR(30) NOT NULL CHECK (action IN ('CREATED', 'UPDATED', 'POSTED', 'CANCELLED', 'REVERSED')),
    previous_data       JSONB,
    new_data            JSONB,
    action_by_user_id   UUID        NOT NULL REFERENCES users(id),
    reason              TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fn_group_expense_audits_expense ON fn_group_expense_audits (expense_id, created_at DESC);
