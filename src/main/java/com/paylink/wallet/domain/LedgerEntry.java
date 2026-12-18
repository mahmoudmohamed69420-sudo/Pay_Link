package com.paylink.wallet.domain;

import com.paylink.shared.contract.LedgerBucket;
import com.paylink.shared.contract.LedgerDirection;
import com.paylink.shared.contract.LedgerEntryResponse;
import com.paylink.shared.contract.LedgerReferenceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * One immutable row of the ledger. There are no setters and Hibernate refuses to update it: a
 * mistake is corrected by posting a new entry, never by editing an old one (FR-5).
 */
@Entity
@Immutable
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @Column(name = "entry_id")
    private UUID id;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reference_type", nullable = false)
    private LedgerReferenceType referenceType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LedgerBucket bucket;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LedgerDirection direction;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {}

    private LedgerEntry(
            UUID walletId,
            LedgerReferenceType referenceType,
            UUID referenceId,
            LedgerBucket bucket,
            LedgerDirection direction,
            BigDecimal amount,
            Instant createdAt) {
        this.id = UUID.randomUUID();
        this.walletId = walletId;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.bucket = bucket;
        this.direction = direction;
        this.amount = Money.positive(amount);
        this.createdAt = createdAt;
    }

    static LedgerEntry post(
            UUID walletId,
            LedgerReferenceType referenceType,
            UUID referenceId,
            LedgerBucket bucket,
            LedgerDirection direction,
            BigDecimal amount,
            Instant createdAt) {
        return new LedgerEntry(
                walletId, referenceType, referenceId, bucket, direction, amount, createdAt);
    }

    /** Credit counts as plus, debit as minus: the sum of these is the bucket balance. */
    public BigDecimal signedAmount() {
        return direction == LedgerDirection.CREDIT ? amount : amount.negate();
    }

    public LedgerEntryResponse toResponse() {
        return new LedgerEntryResponse(
                id, referenceType, referenceId, bucket, direction, Money.forApi(amount), createdAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getWalletId() {
        return walletId;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public LedgerReferenceType getReferenceType() {
        return referenceType;
    }

    public LedgerBucket getBucket() {
        return bucket;
    }

    public LedgerDirection getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
