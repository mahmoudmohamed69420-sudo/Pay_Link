-- Every payment attempt that reaches the fraud chain (module: fraud). Used by the velocity rule.
CREATE TABLE fraud_attempts (
    attempt_id   UUID           NOT NULL,
    customer_id  UUID           NOT NULL,
    amount       DECIMAL(19, 4) NOT NULL,
    attempted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    decision     VARCHAR(30)    NOT NULL,
    CONSTRAINT pk_fraud_attempts PRIMARY KEY (attempt_id),
    CONSTRAINT fk_fraud_attempts_user FOREIGN KEY (customer_id) REFERENCES users (user_id)
);
CREATE INDEX idx_fraud_attempts_customer_time ON fraud_attempts (customer_id, attempted_at);
