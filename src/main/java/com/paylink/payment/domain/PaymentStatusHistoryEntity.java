package com.paylink.payment.domain;

import com.paylink.shared.contract.PaymentState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Append-only audit row in {@code payment_status_history}. */
@Entity
@Table(name = "payment_status_history")
public class PaymentStatusHistoryEntity {

  @Id
  @Column(name = "history_id")
  private UUID id;

  @Column(name = "payment_id", nullable = false)
  private UUID paymentId;

  @Enumerated(EnumType.STRING)
  @Column(name = "from_status", length = 32)
  private PaymentState fromStatus;

  @Enumerated(EnumType.STRING)
  @Column(name = "to_status", nullable = false, length = 32)
  private PaymentState toStatus;

  @Column(name = "reason")
  private String reason;

  @Column(name = "changed_at", nullable = false)
  private Instant changedAt;

  /** JPA no-arg constructor. */
  protected PaymentStatusHistoryEntity() {}

  /** Creates a status transition history record. */
  public static PaymentStatusHistoryEntity record(
      UUID paymentId,
      PaymentState fromStatus,
      PaymentState toStatus,
      String reason,
      Instant changedAt) {
    PaymentStatusHistoryEntity entry = new PaymentStatusHistoryEntity();
    entry.id = UUID.randomUUID();
    entry.paymentId = paymentId;
    entry.fromStatus = fromStatus;
    entry.toStatus = toStatus;
    entry.reason = reason;
    entry.changedAt = changedAt;
    return entry;
  }

  public UUID getId() {
    return id;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  public PaymentState getFromStatus() {
    return fromStatus;
  }

  public PaymentState getToStatus() {
    return toStatus;
  }

  public String getReason() {
    return reason;
  }

  public Instant getChangedAt() {
    return changedAt;
  }
}
