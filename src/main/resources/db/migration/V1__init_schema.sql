-- =============================================================================
-- PayLink Phase 1 — Initial PostgreSQL 16+ Schema (19 ER tables + reconciled additions)
-- Flyway owns DDL, constraints, and indexes; JPA entities validate against this schema.
-- =============================================================================

-- =============================================================================
-- 1. USER & ACCOUNT MANAGEMENT
-- =============================================================================

CREATE TABLE users (
    user_id            UUID         PRIMARY KEY,
    -- [ADDITION 1/6 beyond ER] US-01 identity details (nullable until RegisterCustomerRequest includes them)
    full_name          VARCHAR(150),
    national_id        VARCHAR(32),
    email              VARCHAR(255) NOT NULL UNIQUE,
    phone_number       VARCHAR(32)  NOT NULL UNIQUE,
    password_hash      VARCHAR(255) NOT NULL,
    role               VARCHAR(32)  NOT NULL,
    verification_level VARCHAR(32)  NOT NULL,
    account_status     VARCHAR(32)  NOT NULL,
    blocked_until      TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_users_role
        CHECK (role IN ('CUSTOMER', 'AGENT', 'ADMIN', 'SUPPORT')),
    CONSTRAINT ck_users_verification_level
        CHECK (verification_level IN ('BASIC', 'VERIFIED')),
    CONSTRAINT ck_users_account_status
        CHECK (account_status IN ('ACTIVE', 'BLOCKED'))
);

CREATE UNIQUE INDEX uq_users_national_id
    ON users (national_id)
    WHERE national_id IS NOT NULL;

CREATE TABLE account_block_history (
    block_id     UUID        PRIMARY KEY,
    user_id      UUID        NOT NULL REFERENCES users (user_id) ON DELETE RESTRICT,
    actor_id     UUID        NOT NULL REFERENCES users (user_id) ON DELETE RESTRICT,
    reason       TEXT        NOT NULL,
    blocked_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    unblocked_at TIMESTAMPTZ,
    CONSTRAINT ck_account_block_history_window
        CHECK (unblocked_at IS NULL OR unblocked_at >= blocked_at)
);

CREATE INDEX idx_account_block_history_user_blocked
    ON account_block_history (user_id, blocked_at DESC);

-- =============================================================================
-- 2. WALLET & LEDGER
-- =============================================================================

CREATE TABLE wallets (
    wallet_id         UUID           PRIMARY KEY,
    user_id           UUID           NOT NULL UNIQUE REFERENCES users (user_id) ON DELETE RESTRICT,
    currency          VARCHAR(3)     NOT NULL DEFAULT 'EGP',
    -- [ADDITION 2/6 beyond ER] Materialized dual balances updated atomically with ledger_entries under SELECT ... FOR UPDATE (FR-3, DEC-02)
    available_balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    held_balance      NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_wallets_currency
        CHECK (char_length(currency) = 3),
    CONSTRAINT ck_wallets_non_negative_balances
        CHECK (available_balance >= 0 AND held_balance >= 0)
);

-- Append-only ledger: no updated_at column; balances are reconciled against ledger_entries.
CREATE TABLE ledger_entries (
    entry_id       UUID           PRIMARY KEY,
    wallet_id      UUID           NOT NULL REFERENCES wallets (wallet_id) ON DELETE RESTRICT,
    reference_id   UUID           NOT NULL,
    reference_type VARCHAR(32)    NOT NULL,
    bucket         VARCHAR(32)    NOT NULL,
    direction      VARCHAR(32)    NOT NULL,
    amount         NUMERIC(19, 4) NOT NULL,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_ledger_entries_reference_type
        CHECK (reference_type IN (
            'TOPUP',
            'PAYMENT_HOLD',
            'PAYMENT_RELEASE',
            'PAYMENT_CAPTURE',
            'FEE_INCOME',
            'AGENT_COMMISSION',
            'REFUND'
        )),
    CONSTRAINT ck_ledger_entries_bucket
        CHECK (bucket IN ('AVAILABLE', 'HELD')),
    CONSTRAINT ck_ledger_entries_direction
        CHECK (direction IN ('CREDIT', 'DEBIT')),
    CONSTRAINT ck_ledger_entries_amount_positive
        CHECK (amount > 0),
    CONSTRAINT uq_ledger_entries_event
        UNIQUE (wallet_id, reference_type, reference_id, bucket)
);

CREATE INDEX idx_ledger_entries_wallet_created
    ON ledger_entries (wallet_id, created_at DESC);

CREATE INDEX idx_ledger_entries_reference
    ON ledger_entries (reference_type, reference_id);

CREATE TABLE topups (
    topup_id   UUID           PRIMARY KEY,
    wallet_id  UUID           NOT NULL REFERENCES wallets (wallet_id) ON DELETE RESTRICT,
    method     VARCHAR(32)    NOT NULL,
    amount     NUMERIC(19, 4) NOT NULL,
    status     VARCHAR(32)    NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_topups_method
        CHECK (method IN ('SIMULATED_CARD', 'AGENT_CASH')),
    CONSTRAINT ck_topups_amount_positive
        CHECK (amount > 0),
    CONSTRAINT ck_topups_status
        CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
);

CREATE INDEX idx_topups_wallet_created
    ON topups (wallet_id, created_at DESC);

-- =============================================================================
-- 3. BILLER CATALOG, FEE RULES & INQUIRIES
-- =============================================================================

CREATE TABLE billers (
    biller_id        UUID         PRIMARY KEY,
    name             VARCHAR(150) NOT NULL,
    code             VARCHAR(50)  NOT NULL UNIQUE,
    integration_type VARCHAR(32)  NOT NULL,
    is_active        BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_billers_integration_type
        CHECK (integration_type IN ('REST_JSON', 'SOAP_XML', 'REST_ASYNC', 'BATCH_CSV'))
);

CREATE TABLE biller_services (
    service_id UUID           PRIMARY KEY,
    biller_id  UUID           NOT NULL REFERENCES billers (biller_id) ON DELETE RESTRICT,
    name       VARCHAR(150)   NOT NULL,
    -- [ADDITION 3/6 beyond ER] Category and per-service amount bounds required by FR-7, ServiceResponse, and PricingPort
    category   VARCHAR(32)    NOT NULL,
    min_amount NUMERIC(19, 4) NOT NULL DEFAULT 5.0000,
    max_amount NUMERIC(19, 4) NOT NULL DEFAULT 10000.0000,
    is_active  BOOLEAN        NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_biller_services_category
        CHECK (category IN ('ELECTRICITY', 'WATER', 'MOBILE_TOPUP', 'INTERNET')),
    CONSTRAINT ck_biller_services_amount_bounds
        CHECK (min_amount >= 0 AND max_amount >= min_amount)
);

CREATE INDEX idx_biller_services_biller_active
    ON biller_services (biller_id, is_active);

CREATE TABLE service_input_fields (
    field_id    UUID         PRIMARY KEY,
    service_id  UUID         NOT NULL REFERENCES biller_services (service_id) ON DELETE RESTRICT,
    field_name  VARCHAR(100) NOT NULL,
    data_type   VARCHAR(32)  NOT NULL,
    is_required BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_service_input_fields_name
        UNIQUE (service_id, field_name)
);

CREATE TABLE fee_rules (
    rule_id        UUID           PRIMARY KEY,
    service_id     UUID           NOT NULL REFERENCES biller_services (service_id) ON DELETE RESTRICT,
    -- [ADDITION 4/6 beyond ER] Dynamic pricing columns (US-10): strategy type, min fee floor, and tier threshold/above fee
    rule_type      VARCHAR(32)    NOT NULL,
    fixed_fee      NUMERIC(19, 4),
    percentage_fee NUMERIC(7, 4),
    min_fee        NUMERIC(19, 4),
    tier_threshold NUMERIC(19, 4),
    tier_above_fee NUMERIC(19, 4),
    promo_discount NUMERIC(19, 4),
    promo_start    TIMESTAMPTZ,
    promo_end      TIMESTAMPTZ,
    is_active      BOOLEAN        NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_fee_rules_rule_type
        CHECK (rule_type IN ('FIXED', 'PERCENTAGE', 'TIERED')),
    CONSTRAINT ck_fee_rules_fixed_fee
        CHECK (fixed_fee IS NULL OR fixed_fee >= 0),
    CONSTRAINT ck_fee_rules_percentage_fee
        CHECK (percentage_fee IS NULL OR (percentage_fee >= 0 AND percentage_fee <= 100)),
    CONSTRAINT ck_fee_rules_min_fee
        CHECK (min_fee IS NULL OR min_fee >= 0),
    CONSTRAINT ck_fee_rules_tier_threshold
        CHECK (tier_threshold IS NULL OR tier_threshold >= 0),
    CONSTRAINT ck_fee_rules_tier_above_fee
        CHECK (tier_above_fee IS NULL OR tier_above_fee >= 0),
    CONSTRAINT ck_fee_rules_promo_discount
        CHECK (promo_discount IS NULL OR promo_discount >= 0),
    CONSTRAINT ck_fee_rules_promo_window
        CHECK (promo_start IS NULL OR promo_end IS NULL OR promo_end >= promo_start)
);

COMMENT ON COLUMN fee_rules.percentage_fee IS
    'Percentage points, e.g. 1.5000 means 1.5%, not 0.0150.';

CREATE INDEX idx_fee_rules_service_active
    ON fee_rules (service_id, is_active);

CREATE TABLE bill_inquiries (
    inquiry_id    UUID           PRIMARY KEY,
    user_id       UUID           NOT NULL REFERENCES users (user_id) ON DELETE RESTRICT,
    service_id    UUID           NOT NULL REFERENCES biller_services (service_id) ON DELETE RESTRICT,
    input_payload JSONB          NOT NULL,
    bill_amount   NUMERIC(19, 4) NOT NULL,
    fee_amount    NUMERIC(19, 4) NOT NULL,
    total_amount  NUMERIC(19, 4) NOT NULL,
    expires_at    TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_bill_inquiries_amounts
        CHECK (
            bill_amount >= 0
            AND fee_amount >= 0
            AND total_amount >= 0
            AND total_amount = bill_amount + fee_amount
        )
);

CREATE INDEX idx_bill_inquiries_user_expires
    ON bill_inquiries (user_id, expires_at DESC);

-- =============================================================================
-- 4. PAYMENTS, STATE HISTORY, CALLBACKS & LIMITS
-- =============================================================================

CREATE TABLE payments (
    payment_id        UUID           PRIMARY KEY,
    payment_reference VARCHAR(64)    NOT NULL UNIQUE,
    idempotency_key   VARCHAR(128)   NOT NULL UNIQUE,
    customer_id       UUID           NOT NULL REFERENCES users (user_id) ON DELETE RESTRICT,
    agent_id          UUID           REFERENCES users (user_id) ON DELETE RESTRICT,
    service_id        UUID           NOT NULL REFERENCES biller_services (service_id) ON DELETE RESTRICT,
    inquiry_id        UUID           REFERENCES bill_inquiries (inquiry_id) ON DELETE RESTRICT,
    input_payload     JSONB          NOT NULL,
    bill_amount       NUMERIC(19, 4) NOT NULL,
    fee_amount        NUMERIC(19, 4) NOT NULL,
    agent_commission  NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    total_debited     NUMERIC(19, 4) NOT NULL,
    current_status    VARCHAR(32)    NOT NULL,
    retry_count       INTEGER        NOT NULL DEFAULT 0,
    -- [ADDITION 5/6 beyond ER] Scheduled retry backoff for UNKNOWN payments (US-17) and idempotency payload hash (DEC-03)
    next_retry_at     TIMESTAMPTZ,
    request_hash      VARCHAR(64),
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_payments_amounts
        CHECK (
            bill_amount >= 0
            AND fee_amount >= 0
            AND agent_commission >= 0
            AND total_debited >= 0
            AND total_debited = bill_amount + fee_amount
        ),
    CONSTRAINT ck_payments_status
        CHECK (current_status IN (
            'INITIATED',
            'FUNDS_HELD',
            'REJECTED',
            'SENT_TO_BILLER',
            'COMPLETED',
            'FAILED',
            'UNKNOWN',
            'REFUNDED'
        )),
    CONSTRAINT ck_payments_retry_count
        CHECK (retry_count >= 0)
);

CREATE INDEX idx_payments_customer_created
    ON payments (customer_id, created_at DESC);

CREATE INDEX idx_payments_status_next_retry
    ON payments (current_status, next_retry_at)
    WHERE current_status IN ('UNKNOWN', 'SENT_TO_BILLER');

CREATE INDEX idx_payments_agent_created
    ON payments (agent_id, created_at DESC)
    WHERE agent_id IS NOT NULL;

CREATE TABLE payment_status_history (
    history_id  UUID        PRIMARY KEY,
    payment_id  UUID        NOT NULL REFERENCES payments (payment_id) ON DELETE RESTRICT,
    from_status VARCHAR(32),
    to_status   VARCHAR(32) NOT NULL,
    reason      TEXT,
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_payment_status_history_from_status
        CHECK (from_status IS NULL OR from_status IN (
            'INITIATED',
            'FUNDS_HELD',
            'REJECTED',
            'SENT_TO_BILLER',
            'COMPLETED',
            'FAILED',
            'UNKNOWN',
            'REFUNDED'
        )),
    CONSTRAINT ck_payment_status_history_to_status
        CHECK (to_status IN (
            'INITIATED',
            'FUNDS_HELD',
            'REJECTED',
            'SENT_TO_BILLER',
            'COMPLETED',
            'FAILED',
            'UNKNOWN',
            'REFUNDED'
        ))
);

CREATE INDEX idx_payment_status_history_payment_changed
    ON payment_status_history (payment_id, changed_at);

CREATE TABLE biller_callbacks (
    callback_id    UUID         PRIMARY KEY,
    payment_id     UUID         NOT NULL REFERENCES payments (payment_id) ON DELETE RESTRICT,
    external_tx_id VARCHAR(150) UNIQUE,
    raw_payload    JSONB        NOT NULL,
    is_processed   BOOLEAN      NOT NULL DEFAULT FALSE,
    received_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_biller_callbacks_payment_received
    ON biller_callbacks (payment_id, received_at DESC);

CREATE TABLE limit_config (
    limit_id             UUID           PRIMARY KEY,
    verification_level   VARCHAR(32)    NOT NULL UNIQUE,
    single_payment_limit NUMERIC(19, 4) NOT NULL,
    daily_payment_limit  NUMERIC(19, 4) NOT NULL,
    updated_at           TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_limit_config_verification_level
        CHECK (verification_level IN ('BASIC', 'VERIFIED')),
    CONSTRAINT ck_limit_config_positive
        CHECK (single_payment_limit > 0 AND daily_payment_limit > 0)
);

-- =============================================================================
-- 5. REFUNDS, NOTIFICATIONS, AUDIT & RECONCILIATION
-- =============================================================================

CREATE TABLE refund_requests (
    refund_id    UUID        PRIMARY KEY,
    payment_id   UUID        NOT NULL UNIQUE REFERENCES payments (payment_id) ON DELETE RESTRICT,
    requested_by UUID        NOT NULL REFERENCES users (user_id) ON DELETE RESTRICT,
    approved_by  UUID        REFERENCES users (user_id) ON DELETE RESTRICT,
    status       VARCHAR(32) NOT NULL,
    reason       TEXT        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_refund_requests_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE TABLE notifications (
    notification_id UUID        PRIMARY KEY,
    user_id         UUID        NOT NULL REFERENCES users (user_id) ON DELETE RESTRICT,
    payment_id      UUID        NOT NULL REFERENCES payments (payment_id) ON DELETE RESTRICT,
    channel         VARCHAR(32) NOT NULL,
    status          VARCHAR(32) NOT NULL,
    retry_count     INTEGER     NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_notifications_channel
        CHECK (channel IN ('SMS', 'PUSH', 'EMAIL')),
    CONSTRAINT ck_notifications_status
        CHECK (status IN ('PENDING', 'SENT', 'UNDELIVERED')),
    CONSTRAINT ck_notifications_retry_count
        CHECK (retry_count >= 0)
);

CREATE INDEX idx_notifications_status_attempt
    ON notifications (status, last_attempt_at);

CREATE INDEX idx_notifications_payment
    ON notifications (payment_id);

-- Append-only audit trail matching AuditRecord (US-22, NFR-05).
CREATE TABLE audit_logs (
    log_id      UUID         PRIMARY KEY,
    actor_id    UUID         REFERENCES users (user_id) ON DELETE RESTRICT,
    -- [ADDITION 6/6 beyond ER] actor_role and reason required by AuditRecord and NFR-05
    actor_role  VARCHAR(32)  NOT NULL,
    action_type VARCHAR(64)  NOT NULL,
    entity_name VARCHAR(100) NOT NULL,
    entity_id   UUID,
    old_values  JSONB,
    new_values  JSONB,
    reason      TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_logs_entity_created
    ON audit_logs (entity_name, entity_id, created_at DESC);

CREATE INDEX idx_audit_logs_actor_created
    ON audit_logs (actor_id, created_at DESC);

CREATE TABLE reconciliation_reports (
    report_id           UUID         PRIMARY KEY,
    settlement_date     DATE         NOT NULL UNIQUE,
    file_name           VARCHAR(255) NOT NULL,
    total_matched       INTEGER      NOT NULL DEFAULT 0,
    total_discrepancies INTEGER      NOT NULL DEFAULT 0,
    generated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_reconciliation_reports_counts
        CHECK (total_matched >= 0 AND total_discrepancies >= 0)
);

CREATE TABLE reconciliation_items (
    item_id            UUID           PRIMARY KEY,
    report_id          UUID           NOT NULL REFERENCES reconciliation_reports (report_id) ON DELETE RESTRICT,
    payment_id         UUID           UNIQUE REFERENCES payments (payment_id) ON DELETE RESTRICT,
    external_reference VARCHAR(150)   NOT NULL,
    settled_amount     NUMERIC(19, 4) NOT NULL,
    match_status       VARCHAR(32)    NOT NULL,
    CONSTRAINT ck_reconciliation_items_amount
        CHECK (settled_amount >= 0),
    CONSTRAINT ck_reconciliation_items_match_status
        CHECK (match_status IN (
            'MATCHED',
            'RESOLVED_COMPLETED',
            'RESOLVED_FAILED',
            'DISCREPANCY'
        ))
);

CREATE INDEX idx_reconciliation_items_report_status
    ON reconciliation_items (report_id, match_status);
