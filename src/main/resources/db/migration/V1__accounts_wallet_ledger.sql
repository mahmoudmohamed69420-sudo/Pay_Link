-- Accounts, wallets, ledger, top-ups, block history, tier limits (module: wallet).
-- Portable SQL: runs on PostgreSQL (production) and H2 in PostgreSQL mode (tests).
-- Money is always DECIMAL(19,4) (NFR-06).

CREATE TABLE users (
    user_id            UUID         NOT NULL,
    email              VARCHAR(255),
    phone_number       VARCHAR(20)  NOT NULL,
    password_hash      VARCHAR(100) NOT NULL,
    role               VARCHAR(20)  NOT NULL,
    verification_level VARCHAR(20)  NOT NULL,
    account_status     VARCHAR(20)  NOT NULL,
    blocked_until      TIMESTAMP WITH TIME ZONE,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (user_id),
    CONSTRAINT uq_users_phone UNIQUE (phone_number),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('CUSTOMER', 'AGENT', 'ADMIN', 'SUPPORT')),
    CONSTRAINT ck_users_level CHECK (verification_level IN ('BASIC', 'VERIFIED')),
    CONSTRAINT ck_users_status CHECK (account_status IN ('ACTIVE', 'BLOCKED'))
);

-- available_balance / held_balance are a projection of ledger_entries. They are only ever changed
-- by the Wallet aggregate in the same transaction that inserts the ledger rows (FR-5), and the
-- CHECK makes a negative balance impossible even if application code is wrong (NFR-01).
CREATE TABLE wallets (
    wallet_id         UUID           NOT NULL,
    user_id           UUID           NOT NULL,
    currency          VARCHAR(3)     NOT NULL,
    available_balance DECIMAL(19, 4) NOT NULL DEFAULT 0,
    held_balance      DECIMAL(19, 4) NOT NULL DEFAULT 0,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_wallets PRIMARY KEY (wallet_id),
    CONSTRAINT uq_wallets_user UNIQUE (user_id),
    CONSTRAINT fk_wallets_user FOREIGN KEY (user_id) REFERENCES users (user_id),
    CONSTRAINT ck_wallets_non_negative CHECK (available_balance >= 0 AND held_balance >= 0)
);

-- Append only: the application maps this table as an immutable entity and exposes no update or
-- delete operation. The unique key makes every business event post at most once per bucket, so a
-- duplicate hold/capture/release/commission is rejected by the database itself.
CREATE TABLE ledger_entries (
    entry_id       UUID           NOT NULL,
    wallet_id      UUID           NOT NULL,
    reference_id   UUID           NOT NULL,
    reference_type VARCHAR(30)    NOT NULL,
    bucket         VARCHAR(10)    NOT NULL,
    direction      VARCHAR(10)    NOT NULL,
    amount         DECIMAL(19, 4) NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_ledger_entries PRIMARY KEY (entry_id),
    CONSTRAINT fk_ledger_wallet FOREIGN KEY (wallet_id) REFERENCES wallets (wallet_id),
    CONSTRAINT uq_ledger_event UNIQUE (wallet_id, reference_type, reference_id, bucket),
    CONSTRAINT ck_ledger_amount CHECK (amount > 0),
    CONSTRAINT ck_ledger_bucket CHECK (bucket IN ('AVAILABLE', 'HELD')),
    CONSTRAINT ck_ledger_direction CHECK (direction IN ('CREDIT', 'DEBIT')),
    CONSTRAINT ck_ledger_type CHECK (reference_type IN (
        'TOPUP', 'PAYMENT_HOLD', 'PAYMENT_RELEASE', 'PAYMENT_CAPTURE',
        'FEE_INCOME', 'AGENT_COMMISSION', 'REFUND'))
);
CREATE INDEX idx_ledger_wallet_created ON ledger_entries (wallet_id, created_at);
CREATE INDEX idx_ledger_reference ON ledger_entries (reference_id);

CREATE TABLE topups (
    topup_id   UUID           NOT NULL,
    wallet_id  UUID           NOT NULL,
    agent_id   UUID,
    method     VARCHAR(20)    NOT NULL,
    amount     DECIMAL(19, 4) NOT NULL,
    status     VARCHAR(20)    NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_topups PRIMARY KEY (topup_id),
    CONSTRAINT fk_topups_wallet FOREIGN KEY (wallet_id) REFERENCES wallets (wallet_id),
    CONSTRAINT fk_topups_agent FOREIGN KEY (agent_id) REFERENCES users (user_id),
    CONSTRAINT ck_topups_amount CHECK (amount > 0),
    CONSTRAINT ck_topups_method CHECK (method IN ('SIMULATED_CARD', 'AGENT_CASH')),
    CONSTRAINT ck_topups_status CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
);

CREATE TABLE account_block_history (
    block_id       UUID         NOT NULL,
    user_id        UUID         NOT NULL,
    actor_id       UUID         NOT NULL,
    reason         VARCHAR(500) NOT NULL,
    blocked_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    blocked_until  TIMESTAMP WITH TIME ZONE,
    unblocked_at   TIMESTAMP WITH TIME ZONE,
    unblocked_by   UUID,
    unblock_reason VARCHAR(500),
    CONSTRAINT pk_account_block_history PRIMARY KEY (block_id),
    CONSTRAINT fk_block_user FOREIGN KEY (user_id) REFERENCES users (user_id),
    CONSTRAINT fk_block_actor FOREIGN KEY (actor_id) REFERENCES users (user_id)
);
CREATE INDEX idx_block_history_user ON account_block_history (user_id);

-- Editable at runtime by an admin (FR-24); the min single payment is in application.yml.
CREATE TABLE limit_config (
    limit_id             UUID           NOT NULL,
    verification_level   VARCHAR(20)    NOT NULL,
    single_payment_limit DECIMAL(19, 4) NOT NULL,
    daily_payment_limit  DECIMAL(19, 4) NOT NULL,
    updated_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_limit_config PRIMARY KEY (limit_id),
    CONSTRAINT uq_limit_level UNIQUE (verification_level),
    CONSTRAINT ck_limit_positive CHECK (single_payment_limit > 0 AND daily_payment_limit > 0)
);

INSERT INTO limit_config (limit_id, verification_level, single_payment_limit,
                          daily_payment_limit, updated_at)
VALUES ('00000000-0000-0000-0000-00000000a001', 'BASIC', 10000.0000, 5000.0000, CURRENT_TIMESTAMP);
INSERT INTO limit_config (limit_id, verification_level, single_payment_limit,
                          daily_payment_limit, updated_at)
VALUES ('00000000-0000-0000-0000-00000000a002', 'VERIFIED', 10000.0000, 30000.0000,
        CURRENT_TIMESTAMP);

-- PayLink's own account. It owns the fee-income wallet and is the actor recorded for
-- system-initiated actions (automatic velocity blocks, biller-driven captures and releases).
-- The password hash is not a valid BCrypt string, so nobody can ever log in as it.
INSERT INTO users (user_id, email, phone_number, password_hash, role, verification_level,
                   account_status, blocked_until, created_at)
VALUES ('00000000-0000-0000-0000-00000000f001', NULL, 'PAYLINK-HOUSE', '!', 'ADMIN', 'VERIFIED',
        'ACTIVE', NULL, CURRENT_TIMESTAMP);
INSERT INTO wallets (wallet_id, user_id, currency, available_balance, held_balance, updated_at)
VALUES ('00000000-0000-0000-0000-00000000f002', '00000000-0000-0000-0000-00000000f001', 'EGP',
        0, 0, CURRENT_TIMESTAMP);
