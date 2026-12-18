package com.paylink.wallet.domain;

import com.paylink.shared.contract.LedgerBucket;
import com.paylink.shared.contract.LedgerDirection;
import com.paylink.shared.contract.LedgerReferenceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A customer's wallet. The two balances are a projection of the ledger: they change only inside
 * this class, and every change returns the {@link LedgerEntry} rows that must be saved in the same
 * transaction. There is no setter for a balance, so "overwrite the balance directly" cannot
 * compile. Callers must load the wallet with a pessimistic lock before using these methods.
 */
@Entity
@Table(name = "wallets")
public class Wallet {

    public static final String CURRENCY = "EGP";

    @Id
    @Column(name = "wallet_id")
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private String currency;

    @Column(name = "available_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal availableBalance;

    @Column(name = "held_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal heldBalance;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Wallet() {}

    private Wallet(UUID userId, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.currency = CURRENCY;
        this.availableBalance = Money.zero();
        this.heldBalance = Money.zero();
        this.updatedAt = now;
    }

    /** A new empty wallet (0.00 available, 0.00 held). */
    public static Wallet open(UUID userId, Instant now) {
        return new Wallet(userId, now);
    }

    /** Money arrives in the available bucket: top-up, fee income, commission, refund. */
    public LedgerEntry credit(
            LedgerReferenceType type, UUID referenceId, BigDecimal amount, Instant now) {
        LedgerEntry entry =
                entry(type, referenceId, LedgerBucket.AVAILABLE, LedgerDirection.CREDIT, amount, now);
        apply(entry, now);
        return entry;
    }

    /** Move available to held for one payment. Fails if available is too low. */
    public List<LedgerEntry> hold(UUID paymentId, BigDecimal amount, Instant now) {
        BigDecimal value = Money.positive(amount);
        if (availableBalance.compareTo(value) < 0) {
            throw new InsufficientFundsException(
                    "Available balance "
                            + Money.forApi(availableBalance)
                            + " is less than "
                            + Money.forApi(value));
        }
        LedgerEntry debit =
                entry(
                        LedgerReferenceType.PAYMENT_HOLD,
                        paymentId,
                        LedgerBucket.AVAILABLE,
                        LedgerDirection.DEBIT,
                        value,
                        now);
        LedgerEntry credit =
                entry(
                        LedgerReferenceType.PAYMENT_HOLD,
                        paymentId,
                        LedgerBucket.HELD,
                        LedgerDirection.CREDIT,
                        value,
                        now);
        apply(debit, now);
        apply(credit, now);
        return List.of(debit, credit);
    }

    /** Give held money back to available (a confirmed failure). */
    public List<LedgerEntry> release(UUID paymentId, BigDecimal amount, Instant now) {
        BigDecimal value = requireHeld(amount);
        LedgerEntry debit =
                entry(
                        LedgerReferenceType.PAYMENT_RELEASE,
                        paymentId,
                        LedgerBucket.HELD,
                        LedgerDirection.DEBIT,
                        value,
                        now);
        LedgerEntry credit =
                entry(
                        LedgerReferenceType.PAYMENT_RELEASE,
                        paymentId,
                        LedgerBucket.AVAILABLE,
                        LedgerDirection.CREDIT,
                        value,
                        now);
        apply(debit, now);
        apply(credit, now);
        return List.of(debit, credit);
    }

    /** Turn held money into a final charge: it leaves the wallet for good. */
    public LedgerEntry capture(UUID paymentId, BigDecimal amount, Instant now) {
        BigDecimal value = requireHeld(amount);
        LedgerEntry entry =
                entry(
                        LedgerReferenceType.PAYMENT_CAPTURE,
                        paymentId,
                        LedgerBucket.HELD,
                        LedgerDirection.DEBIT,
                        value,
                        now);
        apply(entry, now);
        return entry;
    }

    /** True if the stored balances equal what the ledger says. */
    public boolean matches(LedgerBalances fromLedger) {
        return availableBalance.compareTo(fromLedger.available()) == 0
                && heldBalance.compareTo(fromLedger.held()) == 0;
    }

    private BigDecimal requireHeld(BigDecimal amount) {
        BigDecimal value = Money.positive(amount);
        if (heldBalance.compareTo(value) < 0) {
            throw new InsufficientFundsException(
                    "Held balance " + Money.forApi(heldBalance) + " is less than " + Money.forApi(value));
        }
        return value;
    }

    private LedgerEntry entry(
            LedgerReferenceType type,
            UUID referenceId,
            LedgerBucket bucket,
            LedgerDirection direction,
            BigDecimal amount,
            Instant now) {
        return LedgerEntry.post(id, type, referenceId, bucket, direction, amount, now);
    }

    /** The only place a balance changes. */
    private void apply(LedgerEntry entry, Instant now) {
        if (entry.getBucket() == LedgerBucket.AVAILABLE) {
            availableBalance = availableBalance.add(entry.signedAmount());
        } else {
            heldBalance = heldBalance.add(entry.signedAmount());
        }
        if (availableBalance.signum() < 0 || heldBalance.signum() < 0) {
            throw new IllegalStateException("Wallet " + id + " would go negative");
        }
        updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAvailableBalance() {
        return availableBalance;
    }

    public BigDecimal getHeldBalance() {
        return heldBalance;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
