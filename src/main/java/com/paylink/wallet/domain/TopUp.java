package com.paylink.wallet.domain;

import com.paylink.shared.contract.TopUpMethod;
import com.paylink.shared.contract.TopUpStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A wallet top-up by simulated card or agent cash. Both are simulated, so they complete at once. */
@Entity
@Table(name = "topups")
public class TopUp {

    @Id
    @Column(name = "topup_id")
    private UUID id;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "agent_id")
    private UUID agentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TopUpMethod method;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TopUpStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TopUp() {}

    public static TopUp completed(
            UUID walletId, TopUpMethod method, UUID agentId, BigDecimal amount, Instant now) {
        TopUp topUp = new TopUp();
        topUp.id = UUID.randomUUID();
        topUp.walletId = walletId;
        topUp.method = method;
        topUp.agentId = method == TopUpMethod.AGENT_CASH ? agentId : null;
        topUp.amount = Money.positive(amount);
        topUp.status = TopUpStatus.COMPLETED;
        topUp.createdAt = now;
        return topUp;
    }

    public UUID getId() {
        return id;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public TopUpMethod getMethod() {
        return method;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public TopUpStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
