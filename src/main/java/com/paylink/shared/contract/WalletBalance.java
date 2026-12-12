package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.util.UUID;

/** Both balances of a wallet, computed from the ledger. */
public record WalletBalance(UUID walletId, BigDecimal availableBalance, BigDecimal heldBalance) {}
