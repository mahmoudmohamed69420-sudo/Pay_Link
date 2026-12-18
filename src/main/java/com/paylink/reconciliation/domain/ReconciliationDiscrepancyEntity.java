package com.paylink.reconciliation.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_discrepancies")
public class ReconciliationDiscrepancyEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false)
  private UUID runId;

  @Column(nullable = false)
  private String paymentReference;

  @Column(nullable = false)
  private String internalState;

  @Column(nullable = false)
  private String billerState;

  @Column(precision = 19, scale = 4)
  private BigDecimal internalAmount;

  @Column(precision = 19, scale = 4)
  private BigDecimal billerAmount;

  /** "STATE_CONFLICT", "AMOUNT_MISMATCH", or "MISSING_IN_PAYLINK". */
  @Column(nullable = false)
  private String discrepancyType;

  @Column(nullable = false)
  private boolean resolved = false;

  @Column(nullable = false)
  private Instant flaggedAt = Instant.now();

  public UUID getId() {
    return id;
  }

  public UUID getRunId() {
    return runId;
  }

  public void setRunId(UUID runId) {
    this.runId = runId;
  }

  public String getPaymentReference() {
    return paymentReference;
  }

  public void setPaymentReference(String paymentReference) {
    this.paymentReference = paymentReference;
  }

  public String getInternalState() {
    return internalState;
  }

  public void setInternalState(String internalState) {
    this.internalState = internalState;
  }

  public String getBillerState() {
    return billerState;
  }

  public void setBillerState(String billerState) {
    this.billerState = billerState;
  }

  public BigDecimal getInternalAmount() {
    return internalAmount;
  }

  public void setInternalAmount(BigDecimal internalAmount) {
    this.internalAmount = internalAmount;
  }

  public BigDecimal getBillerAmount() {
    return billerAmount;
  }

  public void setBillerAmount(BigDecimal billerAmount) {
    this.billerAmount = billerAmount;
  }

  public String getDiscrepancyType() {
    return discrepancyType;
  }

  public void setDiscrepancyType(String discrepancyType) {
    this.discrepancyType = discrepancyType;
  }

  public boolean isResolved() {
    return resolved;
  }

  public void setResolved(boolean resolved) {
    this.resolved = resolved;
  }

  public Instant getFlaggedAt() {
    return flaggedAt;
  }
}
