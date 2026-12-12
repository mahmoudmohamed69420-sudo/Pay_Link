package com.paylink.wallet.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** GET /api/v1/wallets/me. Both balances are derived from the ledger. */
public record WalletResponse(
        UUID walletId,
        String currency,
        BigDecimal availableBalance,
        BigDecimal heldBalance,
        Instant asOf) {}
