package com.paylink.wallet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One block of an account, kept with who did it, why, and how it ended. */
@Entity
@Table(name = "account_block_history")
public class AccountBlockHistory {

    @Id
    @Column(name = "block_id")
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(nullable = false)
    private String reason;

    @Column(name = "blocked_at", nullable = false)
    private Instant blockedAt;

    @Column(name = "blocked_until")
    private Instant blockedUntil;

    @Column(name = "unblocked_at")
    private Instant unblockedAt;

    @Column(name = "unblocked_by")
    private UUID unblockedBy;

    @Column(name = "unblock_reason")
    private String unblockReason;

    protected AccountBlockHistory() {}

    public static AccountBlockHistory opened(
            UUID userId, UUID actorId, String reason, Instant blockedAt, Instant blockedUntil) {
        AccountBlockHistory history = new AccountBlockHistory();
        history.id = UUID.randomUUID();
        history.userId = userId;
        history.actorId = actorId;
        history.reason = reason;
        history.blockedAt = blockedAt;
        history.blockedUntil = blockedUntil;
        return history;
    }

    public void close(UUID actor, String closingReason, Instant at) {
        this.unblockedAt = at;
        this.unblockedBy = actor;
        this.unblockReason = closingReason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getReason() {
        return reason;
    }

    public Instant getBlockedAt() {
        return blockedAt;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public Instant getUnblockedAt() {
        return unblockedAt;
    }

    public UUID getUnblockedBy() {
        return unblockedBy;
    }

    public String getUnblockReason() {
        return unblockReason;
    }
}
