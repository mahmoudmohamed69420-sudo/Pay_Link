package com.paylink.wallet.service;

import com.paylink.shared.contract.LedgerBucket;
import com.paylink.shared.contract.LedgerDirection;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.repo.LedgerEntryRepository;
import com.paylink.wallet.repo.WalletRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Small ledger-consistency read service used by operations and integration tests. */
@Service
public class WalletService {
  private final WalletRepository wallets;
  private final LedgerEntryRepository ledger;

  public WalletService(WalletRepository wallets, LedgerEntryRepository ledger) {
    this.wallets = wallets;
    this.ledger = ledger;
  }

  public boolean isConsistentWithLedger(UUID userId) {
    Wallet wallet = wallets.findByUserId(userId).orElse(null);
    if (wallet == null) {
      return false;
    }
    BigDecimal availableCredits =
        ledger.sumAmount(wallet.getId(), LedgerBucket.AVAILABLE, LedgerDirection.CREDIT);
    BigDecimal availableDebits =
        ledger.sumAmount(wallet.getId(), LedgerBucket.AVAILABLE, LedgerDirection.DEBIT);
    BigDecimal heldCredits =
        ledger.sumAmount(wallet.getId(), LedgerBucket.HELD, LedgerDirection.CREDIT);
    BigDecimal heldDebits =
        ledger.sumAmount(wallet.getId(), LedgerBucket.HELD, LedgerDirection.DEBIT);
    BigDecimal available = zeroIfNull(availableCredits).subtract(zeroIfNull(availableDebits));
    BigDecimal held = zeroIfNull(heldCredits).subtract(zeroIfNull(heldDebits));
    return available.compareTo(wallet.getAvailableBalance()) == 0
        && held.compareTo(wallet.getHeldBalance()) == 0;
  }

  private static BigDecimal zeroIfNull(BigDecimal value) {
    return value == null ? BigDecimal.ZERO : value;
  }
}
