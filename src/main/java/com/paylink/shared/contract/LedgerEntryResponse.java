package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Read model of a ledger row. Shared by wallet history and the support payment timeline. */
public record LedgerEntryResponse(
        UUID entryId,
        LedgerReferenceType referenceType,
        UUID referenceId,
        LedgerBucket bucket,
        LedgerDirection direction,
        BigDecimal amount,
        Instant createdAt) {}
