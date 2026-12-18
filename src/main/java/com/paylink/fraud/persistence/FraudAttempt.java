package com.paylink.fraud.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One payment attempt that reached the fraud chain, with its outcome. */
@Entity
@Table(name = "fraud_attempts")
public class FraudAttempt {

    @Id
    @Column(name = "attempt_id")
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "attempted_at", nullable = false)
    private Instant attemptedAt;

    @Column(nullable = false)
    private String decision;

    protected FraudAttempt() {}

    public FraudAttempt(UUID customerId, BigDecimal amount, Instant attemptedAt, String decision) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.amount = amount.setScale(4, java.math.RoundingMode.HALF_UP);
        this.attemptedAt = attemptedAt;
        this.decision = decision;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }

    public String getDecision() {
        return decision;
    }
}
