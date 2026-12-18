package com.paylink.wallet.service;

import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.LedgerBucket;
import com.paylink.shared.contract.LedgerDirection;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.util.AuditJson;
import com.paylink.wallet.domain.LedgerBalances;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.Money;
import com.paylink.wallet.repo.LedgerEntryRepository;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The single door through which ledger rows are written. Every row saved here gets an audit record
 * in the same transaction, so ledger and audit log can never disagree (FR-25, NFR-05).
 */
@Service
public class LedgerService {

    private final LedgerEntryRepository ledger;
    private final AuditPort audit;

    public LedgerService(LedgerEntryRepository ledger, AuditPort audit) {
        this.ledger = ledger;
        this.audit = audit;
    }

    /** Must run inside the transaction that also updates the wallet balances. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(Collection<LedgerEntry> entries, UUID actorId, String actorRole, String why) {
        for (LedgerEntry entry : entries) {
            ledger.save(entry);
            audit.record(
                    new AuditRecord(
                            actorId,
                            actorRole,
                            "LEDGER_" + entry.getReferenceType(),
                            "LedgerEntry",
                            entry.getId(),
                            null,
                            AuditJson.of(
                                    "walletId", entry.getWalletId(),
                                    "referenceId", entry.getReferenceId(),
                                    "bucket", entry.getBucket(),
                                    "direction", entry.getDirection(),
                                    "amount", entry.getAmount().toPlainString()),
                            why,
                            entry.getCreatedAt()));
        }
    }

    /** Both balances recomputed from ledger rows only (US-05). */
    @Transactional(readOnly = true)
    public LedgerBalances balancesFromLedger(UUID walletId) {
        return new LedgerBalances(
                net(walletId, LedgerBucket.AVAILABLE), net(walletId, LedgerBucket.HELD));
    }

    private BigDecimal net(UUID walletId, LedgerBucket bucket) {
        BigDecimal credits = ledger.sumAmount(walletId, bucket, LedgerDirection.CREDIT);
        BigDecimal debits = ledger.sumAmount(walletId, bucket, LedgerDirection.DEBIT);
        BigDecimal c = credits == null ? Money.zero() : credits;
        BigDecimal d = debits == null ? Money.zero() : debits;
        return c.subtract(d);
    }
}
