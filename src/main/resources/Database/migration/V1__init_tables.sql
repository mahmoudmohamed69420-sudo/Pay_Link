-- 1. Pricing Module Tables
CREATE TABLE fee_rules (
    id BIGSERIAL PRIMARY KEY,
    service_code VARCHAR(100),
    fee_type VARCHAR(50) NOT NULL,
    value DECIMAL(19, 4) NOT NULL,
    active BOOLEAN DEFAULT TRUE
);

CREATE TABLE promotions (
    id BIGSERIAL PRIMARY KEY,
    promo_code VARCHAR(50) UNIQUE NOT NULL,
    discount_amount DECIMAL(19, 4) NOT NULL,
    active BOOLEAN DEFAULT TRUE
);

-- 2. Notification Module Table
CREATE TABLE notification_logs (
    id BIGSERIAL PRIMARY KEY,
    recipient VARCHAR(255) NOT NULL,
    channel VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL
);

-- 3. Audit Module Table
CREATE TABLE audit_logs (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(255) NOT NULL,
    actor VARCHAR(255) NOT NULL,
    timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4. Reconciliation Module Tables
CREATE TABLE reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_date DATE NOT NULL,
    status VARCHAR(50) NOT NULL
);

CREATE TABLE reconciliation_discrepancies (
    id BIGSERIAL PRIMARY KEY,
    transaction_ref VARCHAR(255) NOT NULL,
    expected_amount DECIMAL(19, 4),
    actual_amount DECIMAL(19, 4),
    reason VARCHAR(100) NOT NULL
);
