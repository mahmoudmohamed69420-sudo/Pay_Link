package com.paylink.shared.port;

import com.paylink.shared.contract.LedgerEntryResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Owned by the wallet module. Read-only views of the ledger for fraud and support. */
public interface LedgerQueryPort {

    /**
     * Money a customer has committed to payments since {@code since}: holds taken in that period
     * minus the releases of those same holds. Completed and in-flight payments count; failed and
     * refunded ones do not.
     */
    BigDecimal netPaymentVolume(UUID customerId, Instant since);

    /** Every ledger row (any wallet) written for one business reference, oldest first. */
    List<LedgerEntryResponse> entriesForReference(UUID referenceId);
}
