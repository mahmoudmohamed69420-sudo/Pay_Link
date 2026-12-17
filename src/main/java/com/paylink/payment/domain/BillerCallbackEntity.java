package com.paylink.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Persisted raw biller callback record in {@code biller_callbacks}. */
@Entity
@Table(name = "biller_callbacks")
public class BillerCallbackEntity {

  @Id
  @Column(name = "callback_id")
  private UUID id;

  @Column(name = "payment_id", nullable = false)
  private UUID paymentId;

  @Column(name = "external_tx_id", unique = true, length = 150)
  private String externalTxId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_payload", nullable = false, columnDefinition = "jsonb")
  private String rawPayload;

  @Column(name = "is_processed", nullable = false)
  private boolean processed;

  @Column(name = "received_at", nullable = false)
  private Instant receivedAt;

  /** JPA no-arg constructor. */
  protected BillerCallbackEntity() {}

  /** Creates a callback record for a payment. */
  public static BillerCallbackEntity of(
      UUID paymentId,
      String externalTxId,
      String rawPayload,
      boolean processed,
      Instant receivedAt) {
    BillerCallbackEntity entity = new BillerCallbackEntity();
    entity.id = UUID.randomUUID();
    entity.paymentId = paymentId;
    entity.externalTxId = externalTxId;
    entity.rawPayload = rawPayload;
    entity.processed = processed;
    entity.receivedAt = receivedAt;
    return entity;
  }

  public UUID getId() {
    return id;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public String getExternalTxId() {
    return externalTxId;
  }

  public String getRawPayload() {
    return rawPayload;
  }

  public boolean isProcessed() {
    return processed;
  }

  public void setProcessed(boolean processed) {
    this.processed = processed;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }
}
