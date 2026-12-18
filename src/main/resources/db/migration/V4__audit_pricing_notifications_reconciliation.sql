CREATE TABLE audit_logs (
  id UUID NOT NULL,
  actor_id UUID,
  actor_role VARCHAR(255) NOT NULL,
  action VARCHAR(255) NOT NULL,
  entity_name VARCHAR(255) NOT NULL,
  entity_id UUID,
  before_state TEXT,
  after_state TEXT,
  reason VARCHAR(500),
  occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_audit_logs PRIMARY KEY (id)
);

CREATE TABLE notification_logs (
  id UUID NOT NULL,
  payment_id UUID NOT NULL,
  payment_reference VARCHAR(255) NOT NULL,
  customer_id UUID NOT NULL,
  channel VARCHAR(255) NOT NULL,
  message VARCHAR(500) NOT NULL,
  status VARCHAR(255) NOT NULL,
  attempt_count INTEGER NOT NULL DEFAULT 0,
  last_error VARCHAR(500),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_notification_logs PRIMARY KEY (id)
);

CREATE TABLE promotions (
  id UUID NOT NULL,
  biller_code VARCHAR(255) NOT NULL,
  starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
  ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT pk_promotions PRIMARY KEY (id)
);

CREATE TABLE reconciliation_runs (
  id UUID NOT NULL,
  biller_code VARCHAR(255) NOT NULL,
  settlement_date DATE NOT NULL,
  total_records INTEGER NOT NULL,
  matched_count INTEGER NOT NULL,
  resolved_unknown_count INTEGER NOT NULL,
  discrepancy_count INTEGER NOT NULL,
  executed_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_reconciliation_runs PRIMARY KEY (id)
);

CREATE TABLE reconciliation_discrepancies (
  id UUID NOT NULL,
  run_id UUID NOT NULL,
  payment_reference VARCHAR(255) NOT NULL,
  internal_state VARCHAR(255) NOT NULL,
  biller_state VARCHAR(255) NOT NULL,
  internal_amount DECIMAL(19,4),
  biller_amount DECIMAL(19,4),
  discrepancy_type VARCHAR(255) NOT NULL,
  resolved BOOLEAN NOT NULL DEFAULT FALSE,
  flagged_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_reconciliation_discrepancies PRIMARY KEY (id)
);

CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_name, entity_id);
CREATE INDEX idx_notification_logs_status ON notification_logs (status);
CREATE INDEX idx_reconciliation_disc_run ON reconciliation_discrepancies (run_id);
