package com.paylink.payment.domain;

import com.paylink.shared.contract.PaymentState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA entity mapped to the {@code payments} table in V1__init_schema.sql. */
@Entity
@Table(name = "payments")
public class PaymentEntity {

  @Id
  @Column(name = "payment_id")
  private UUID id;

  @Column(name = "payment_reference", nullable = false, unique = true, length = 64)
  private String paymentReference;

  @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
  private String idempotencyKey;

  @Column(name = "customer_id", nullable = false)
  private UUID customerId;

  @Column(name = "agent_id")
  private UUID agentId;

  @Column(name = "service_id", nullable = false)
  private UUID serviceId;

  @Column(name = "inquiry_id")
  private UUID inquiryId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "input_payload", nullable = false, columnDefinition = "jsonb")
  private String inputPayload;

  @Column(name = "bill_amount", nullable = false, precision = 19, scale = 4)
  private BigDecimal billAmount;

  @Column(name = "fee_amount", nullable = false, precision = 19, scale = 4)
  private BigDecimal feeAmount;

  @Column(name = "agent_commission", nullable = false, precision = 19, scale = 4)
  private BigDecimal agentCommission;

  @Column(name = "total_debited", nullable = false, precision = 19, scale = 4)
  private BigDecimal totalDebited;

  @Enumerated(EnumType.STRING)
  @Column(name = "current_status", nullable = false, length = 32)
  private PaymentState currentStatus;

  @Column(name = "retry_count", nullable = false)
  private int retryCount;

  @Column(name = "next_retry_at")
  private Instant nextRetryAt;

  @Column(name = "request_hash", length = 64)
  private String requestHash;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  /** JPA no-arg constructor. */
  protected PaymentEntity() {}

  /** Creates a new payment entity in {@link PaymentState#INITIATED}. */
  public static PaymentEntity initiate(
      UUID id,
      String paymentReference,
      String idempotencyKey,
      UUID customerId,
      UUID agentId,
      UUID serviceId,
      UUID inquiryId,
      String inputPayload,
      BigDecimal billAmount,
      BigDecimal feeAmount,
      BigDecimal agentCommission,
      BigDecimal totalDebited,
      String requestHash,
      Instant createdAt) {
    PaymentEntity entity = new PaymentEntity();
    entity.id = id;
    entity.paymentReference = paymentReference;
    entity.idempotencyKey = idempotencyKey;
    entity.customerId = customerId;
    entity.agentId = agentId;
    entity.serviceId = serviceId;
    entity.inquiryId = inquiryId;
    entity.inputPayload = inputPayload;
    entity.billAmount = billAmount;
    entity.feeAmount = feeAmount;
    entity.agentCommission = agentCommission;
    entity.totalDebited = totalDebited;
    entity.currentStatus = PaymentState.INITIATED;
    entity.retryCount = 0;
    entity.requestHash = requestHash;
    entity.createdAt = createdAt;
    return entity;
  }

  public UUID getId() {
    return id;
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public UUID getCustomerId() {
    return customerId;
  }

  public UUID getAgentId() {
    return agentId;
  }

  public UUID getServiceId() {
    return serviceId;
  }

  public UUID getInquiryId() {
    return inquiryId;
  }

  public String getInputPayload() {
    return inputPayload;
  }

  public BigDecimal getBillAmount() {
    return billAmount;
  }

  public BigDecimal getFeeAmount() {
    return feeAmount;
  }

  public BigDecimal getAgentCommission() {
    return agentCommission;
  }

  public BigDecimal getTotalDebited() {
    return totalDebited;
  }

  public PaymentState getCurrentStatus() {
    return currentStatus;
  }

  public void setCurrentStatus(PaymentState currentStatus) {
    this.currentStatus = currentStatus;
  }

  public int getRetryCount() {
    return retryCount;
  }

  public void setRetryCount(int retryCount) {
    this.retryCount = retryCount;
  }

  public void setAgentCommission(BigDecimal agentCommission) {
    this.agentCommission = agentCommission;
  }

  public Instant getNextRetryAt() {
    return nextRetryAt;
  }

  public void setNextRetryAt(Instant nextRetryAt) {
    this.nextRetryAt = nextRetryAt;
  }

  public String getRequestHash() {
    return requestHash;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
