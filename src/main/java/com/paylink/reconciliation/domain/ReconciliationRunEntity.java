package com.paylink.reconciliation.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_runs")
public class ReconciliationRunEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false)
  private String billerCode;

  @Column(nullable = false)
  private LocalDate settlementDate;

  @Column(nullable = false)
  private int totalRecords;

  @Column(nullable = false)
  private int matchedCount;

  @Column(nullable = false)
  private int resolvedUnknownCount;

  @Column(nullable = false)
  private int discrepancyCount;

  @Column(nullable = false)
  private Instant executedAt = Instant.now();

  public UUID getId() {
    return id;
  }

  public String getBillerCode() {
    return billerCode;
  }

  public void setBillerCode(String billerCode) {
    this.billerCode = billerCode;
  }

  public LocalDate getSettlementDate() {
    return settlementDate;
  }

  public void setSettlementDate(LocalDate settlementDate) {
    this.settlementDate = settlementDate;
  }

  public int getTotalRecords() {
    return totalRecords;
  }

  public void setTotalRecords(int totalRecords) {
    this.totalRecords = totalRecords;
  }

  public int getMatchedCount() {
    return matchedCount;
  }

  public void setMatchedCount(int matchedCount) {
    this.matchedCount = matchedCount;
  }

  public int getResolvedUnknownCount() {
    return resolvedUnknownCount;
  }

  public void setResolvedUnknownCount(int resolvedUnknownCount) {
    this.resolvedUnknownCount = resolvedUnknownCount;
  }

  public int getDiscrepancyCount() {
    return discrepancyCount;
  }

  public void setDiscrepancyCount(int discrepancyCount) {
    this.discrepancyCount = discrepancyCount;
  }

  public Instant getExecutedAt() {
    return executedAt;
  }
}
