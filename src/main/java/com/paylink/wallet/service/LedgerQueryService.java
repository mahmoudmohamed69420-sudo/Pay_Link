package com.paylink.wallet.service;

import com.paylink.shared.contract.LedgerBucket;
import com.paylink.shared.contract.LedgerEntryResponse;
import com.paylink.shared.contract.LedgerReferenceType;
import com.paylink.shared.port.LedgerQueryPort;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.Money;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.repo.LedgerEntryRepository;
import com.paylink.wallet.repo.WalletRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only ledger views for the fraud and support modules. */
@Service
public class LedgerQueryService implements LedgerQueryPort {

    private final WalletRepository wallets;
    private final LedgerEntryRepository ledger;

    public LedgerQueryService(WalletRepository wallets, LedgerEntryRepository ledger) {
        this.wallets = wallets;
        this.ledger = ledger;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal netPaymentVolume(UUID customerId, Instant since) {
        Optional<Wallet> wallet = wallets.findByUserId(customerId);
        if (wallet.isEmpty()) {
            return Money.zero();
        }
        UUID walletId = wallet.get().getId();
        BigDecimal held =
                ledger.sumHoldsSince(
                        walletId,
                        LedgerBucket.AVAILABLE,
                        LedgerReferenceType.PAYMENT_HOLD,
                        since);
        BigDecimal released =
                ledger.sumReleasesOfHoldsSince(
                        walletId,
                        LedgerBucket.AVAILABLE,
                        LedgerReferenceType.PAYMENT_HOLD,
                        LedgerReferenceType.PAYMENT_RELEASE,
                        since);
        BigDecimal in = held == null ? Money.zero() : held;
        BigDecimal out = released == null ? Money.zero() : released;
        return in.subtract(out);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> entriesForReference(UUID referenceId) {
        return ledger.findByReferenceIdOrderByCreatedAtAscIdAsc(referenceId).stream()
                .map(LedgerEntry::toResponse)
                .toList();
    }
}
