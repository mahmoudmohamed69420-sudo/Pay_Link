package com.paylink.wallet.domain;

import com.paylink.shared.contract.VerificationLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Editable payment limits for one verification tier. */
@Entity
@Table(name = "limit_config")
public class LimitConfig {
  @Id
  @Column(name = "limit_id")
  private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(name = "verification_level", nullable = false)
  private VerificationLevel verificationLevel;

  @Column(name = "single_payment_limit", nullable = false, precision = 19, scale = 4)
  private BigDecimal singlePaymentLimit;

  @Column(name = "daily_payment_limit", nullable = false, precision = 19, scale = 4)
  private BigDecimal dailyPaymentLimit;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected LimitConfig() {}

  /** Updates both tier limits; both must be strictly positive. */
  public void update(BigDecimal singlePaymentLimit, BigDecimal dailyPaymentLimit, Instant now) {
    this.singlePaymentLimit = Money.positive(singlePaymentLimit);
    this.dailyPaymentLimit = Money.positive(dailyPaymentLimit);
    this.updatedAt = now;
  }

  public UUID getId() {
    return id;
  }

  public VerificationLevel getVerificationLevel() {
    return verificationLevel;
  }

  public BigDecimal getSinglePaymentLimit() {
    return singlePaymentLimit;
  }

  public BigDecimal getDailyPaymentLimit() {
    return dailyPaymentLimit;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
