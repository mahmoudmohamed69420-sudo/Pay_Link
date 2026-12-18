-- Catalog, pricing, inquiry, payment, history, and callback tables.

CREATE TABLE billers (
  id UUID NOT NULL,
  name VARCHAR(150) NOT NULL,
  code VARCHAR(50) NOT NULL,
  integration_type VARCHAR(32) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT pk_billers PRIMARY KEY (id),
  CONSTRAINT uq_billers_code UNIQUE (code),
  CONSTRAINT ck_billers_integration CHECK (integration_type IN ('REST_JSON', 'SOAP_XML', 'REST_ASYNC', 'BATCH_CSV'))
);

CREATE TABLE biller_services (
  id UUID NOT NULL,
  biller_id UUID NOT NULL,
  name VARCHAR(150) NOT NULL,
  category VARCHAR(32) NOT NULL,
  min_amount DECIMAL(19,4) NOT NULL DEFAULT 5.0000,
  max_amount DECIMAL(19,4) NOT NULL DEFAULT 10000.0000,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT pk_biller_services PRIMARY KEY (id),
  CONSTRAINT fk_services_biller FOREIGN KEY (biller_id) REFERENCES billers (id),
  CONSTRAINT ck_service_category CHECK (category IN ('ELECTRICITY', 'WATER', 'MOBILE_TOPUP', 'INTERNET'))
);

CREATE TABLE service_input_fields (
  service_id UUID NOT NULL,
  field_name VARCHAR(100) NOT NULL,
  data_type VARCHAR(32) NOT NULL,
  required BOOLEAN NOT NULL,
  CONSTRAINT pk_service_input_fields PRIMARY KEY (service_id, field_name),
  CONSTRAINT fk_input_service FOREIGN KEY (service_id) REFERENCES biller_services (id)
);

CREATE TABLE fee_rules (
  id UUID NOT NULL,
  category VARCHAR(32) NOT NULL,
  strategy_type VARCHAR(32) NOT NULL,
  primary_value DECIMAL(19,4) NOT NULL,
  secondary_value DECIMAL(19,4),
  min_fee DECIMAL(19,4),
  tier_threshold DECIMAL(19,4),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT pk_fee_rules PRIMARY KEY (id),
  CONSTRAINT uq_fee_rules_category UNIQUE (category),
  CONSTRAINT ck_fee_rule_category CHECK (category IN ('ELECTRICITY', 'WATER', 'MOBILE_TOPUP', 'INTERNET'))
);

CREATE TABLE bill_inquiries (
  inquiry_id UUID NOT NULL,
  user_id UUID NOT NULL,
  service_id UUID NOT NULL,
  input_payload JSONB NOT NULL,
  bill_amount DECIMAL(19,4) NOT NULL,
  fee_amount DECIMAL(19,4) NOT NULL,
  total_amount DECIMAL(19,4) NOT NULL,
  expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_bill_inquiries PRIMARY KEY (inquiry_id),
  CONSTRAINT fk_inquiry_user FOREIGN KEY (user_id) REFERENCES users (user_id),
  CONSTRAINT fk_inquiry_service FOREIGN KEY (service_id) REFERENCES biller_services (id),
  CONSTRAINT ck_inquiry_amounts CHECK (bill_amount >= 0 AND fee_amount >= 0 AND total_amount >= 0 AND total_amount = bill_amount + fee_amount)
);

CREATE TABLE payments (
  payment_id UUID NOT NULL,
  payment_reference VARCHAR(64) NOT NULL,
  idempotency_key VARCHAR(128) NOT NULL,
  customer_id UUID NOT NULL,
  agent_id UUID,
  service_id UUID NOT NULL,
  inquiry_id UUID,
  input_payload JSONB NOT NULL,
  bill_amount DECIMAL(19,4) NOT NULL,
  fee_amount DECIMAL(19,4) NOT NULL,
  agent_commission DECIMAL(19,4) NOT NULL DEFAULT 0.0000,
  total_debited DECIMAL(19,4) NOT NULL,
  current_status VARCHAR(32) NOT NULL,
  retry_count INTEGER NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMP WITH TIME ZONE,
  request_hash VARCHAR(64),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_payments PRIMARY KEY (payment_id),
  CONSTRAINT uq_payments_reference UNIQUE (payment_reference),
  CONSTRAINT uq_payments_idempotency UNIQUE (idempotency_key),
  CONSTRAINT fk_payments_customer FOREIGN KEY (customer_id) REFERENCES users (user_id),
  CONSTRAINT fk_payments_agent FOREIGN KEY (agent_id) REFERENCES users (user_id),
  CONSTRAINT fk_payments_service FOREIGN KEY (service_id) REFERENCES biller_services (id),
  CONSTRAINT fk_payments_inquiry FOREIGN KEY (inquiry_id) REFERENCES bill_inquiries (inquiry_id),
  CONSTRAINT ck_payments_status CHECK (current_status IN ('INITIATED','FUNDS_HELD','REJECTED','SENT_TO_BILLER','COMPLETED','FAILED','UNKNOWN','REFUNDED')),
  CONSTRAINT ck_payments_retry CHECK (retry_count >= 0)
);
CREATE INDEX idx_payments_status_next_retry ON payments (current_status, next_retry_at);

CREATE TABLE payment_status_history (
  history_id UUID NOT NULL,
  payment_id UUID NOT NULL,
  from_status VARCHAR(32),
  to_status VARCHAR(32) NOT NULL,
  reason TEXT,
  changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_payment_history PRIMARY KEY (history_id),
  CONSTRAINT fk_history_payment FOREIGN KEY (payment_id) REFERENCES payments (payment_id)
);
CREATE INDEX idx_payment_history_payment_changed ON payment_status_history (payment_id, changed_at);

CREATE TABLE biller_callbacks (
  callback_id UUID NOT NULL,
  payment_id UUID NOT NULL,
  external_tx_id VARCHAR(150),
  raw_payload JSONB NOT NULL,
  is_processed BOOLEAN NOT NULL DEFAULT FALSE,
  received_at TIMESTAMP WITH TIME ZONE NOT NULL,
  CONSTRAINT pk_biller_callbacks PRIMARY KEY (callback_id),
  CONSTRAINT uq_biller_callbacks_external UNIQUE (external_tx_id),
  CONSTRAINT fk_callback_payment FOREIGN KEY (payment_id) REFERENCES payments (payment_id)
);
