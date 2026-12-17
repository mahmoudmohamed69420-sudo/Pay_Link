package com.paylink.wallet.domain;

import java.math.BigDecimal;

/** Both balances as recomputed from ledger rows alone. */
public record LedgerBalances(BigDecimal available, BigDecimal held) {}
