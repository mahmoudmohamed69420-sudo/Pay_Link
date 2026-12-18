package com.paylink.pricing.domain;

import com.paylink.shared.contract.ServiceCategory;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "fee_rules")
public class FeeRuleEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, unique = true)
  private ServiceCategory category;

  /** "FIXED", "PERCENTAGE", or "TIERED". */
  @Column(nullable = false)
  private String strategyType;

  @Column(nullable = false, precision = 19, scale = 4)
  private BigDecimal primaryValue;

  @Column(precision = 19, scale = 4)
  private BigDecimal secondaryValue;

  @Column(precision = 19, scale = 4)
  private BigDecimal minFee;

  @Column(precision = 19, scale = 4)
  private BigDecimal tierThreshold;

  @Column(nullable = false)
  private boolean active = true;

  public UUID getId() {
    return id;
  }

  public ServiceCategory getCategory() {
    return category;
  }

  public void setCategory(ServiceCategory category) {
    this.category = category;
  }

  public String getStrategyType() {
    return strategyType;
  }

  public void setStrategyType(String strategyType) {
    this.strategyType = strategyType;
  }

  public BigDecimal getPrimaryValue() {
    return primaryValue;
  }

  public void setPrimaryValue(BigDecimal primaryValue) {
    this.primaryValue = primaryValue;
  }

  public BigDecimal getSecondaryValue() {
    return secondaryValue;
  }

  public void setSecondaryValue(BigDecimal secondaryValue) {
    this.secondaryValue = secondaryValue;
  }

  public BigDecimal getMinFee() {
    return minFee;
  }

  public void setMinFee(BigDecimal minFee) {
    this.minFee = minFee;
  }

  public BigDecimal getTierThreshold() {
    return tierThreshold;
  }

  public void setTierThreshold(BigDecimal tierThreshold) {
    this.tierThreshold = tierThreshold;
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }
}
