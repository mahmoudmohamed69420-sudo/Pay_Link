package com.paylink.wallet.service;

import com.paylink.shared.contract.CaptureRequest;
import com.paylink.shared.contract.HoldRequest;
import com.paylink.shared.contract.HoldResult;
import com.paylink.shared.contract.LedgerReferenceType;
import com.paylink.shared.contract.ReleaseRequest;
import com.paylink.shared.contract.SystemAccounts;
import com.paylink.shared.contract.WalletBalance;
import com.paylink.shared.error.NotFoundException;
import com.paylink.shared.port.WalletPort;
import com.paylink.wallet.domain.InsufficientFundsException;
import com.paylink.wallet.domain.LedgerBalances;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.repo.WalletRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Production implementation of {@link WalletPort} backed by pessimistic locking and the ledger. */
@Service
public class WalletPortService implements WalletPort {

  private final WalletRepository wallets;
  private final LedgerService ledgerService;
  private final Clock clock;

  public WalletPortService(WalletRepository wallets, LedgerService ledgerService, Clock clock) {
    this.wallets = wallets;
    this.ledgerService = ledgerService;
    this.clock = clock;
  }

  @Override
  @Transactional
  public HoldResult holdFunds(HoldRequest request) {
    Wallet wallet = findForUpdate(request.customerId());
    try {
      List<LedgerEntry> entries =
          wallet.hold(request.paymentId(), request.amount(), clock.instant());
      ledgerService.append(
          entries,
          SystemAccounts.HOUSE_USER_ID,
          SystemAccounts.SYSTEM_ROLE,
          "Hold funds for payment " + request.paymentId());
      return HoldResult.success();
    } catch (InsufficientFundsException ex) {
      return HoldResult.insufficientFunds();
    }
  }

  @Override
  @Transactional
  public void captureHold(CaptureRequest request) {
    BigDecimal fee = request.serviceFee() == null ? BigDecimal.ZERO : request.serviceFee();
    BigDecimal commission =
        request.agentCommission() == null ? BigDecimal.ZERO : request.agentCommission();
    boolean creditAgent = request.agentWalletOwnerId() != null && commission.signum() > 0;
    BigDecimal effectiveCommission = creditAgent ? commission : BigDecimal.ZERO;
    BigDecimal houseShare = fee.subtract(effectiveCommission);
    if (houseShare.signum() < 0) {
      throw new IllegalArgumentException("Agent commission exceeds service fee");
    }
    boolean creditHouse = houseShare.signum() > 0;

    Set<UUID> userIds = new HashSet<>();
    userIds.add(request.customerId());
    if (creditHouse) {
      userIds.add(SystemAccounts.HOUSE_USER_ID);
    }
    if (creditAgent) {
      userIds.add(request.agentWalletOwnerId());
    }

    Map<UUID, Wallet> locked =
        wallets.findByUserIdInForUpdate(userIds).stream()
            .collect(Collectors.toMap(Wallet::getUserId, Function.identity()));

    Wallet customer = requireWallet(locked, request.customerId());
    Instant now = clock.instant();
    BigDecimal total = request.billAmount().add(fee);

    List<LedgerEntry> entries = new ArrayList<>();
    entries.add(customer.capture(request.paymentId(), total, now));
    if (creditHouse) {
      Wallet house = requireWallet(locked, SystemAccounts.HOUSE_USER_ID);
      entries.add(
          house.credit(LedgerReferenceType.FEE_INCOME, request.paymentId(), houseShare, now));
    }
    if (creditAgent) {
      Wallet agent = requireWallet(locked, request.agentWalletOwnerId());
      entries.add(
          agent.credit(
              LedgerReferenceType.AGENT_COMMISSION, request.paymentId(), effectiveCommission, now));
    }

    ledgerService.append(
        entries,
        SystemAccounts.HOUSE_USER_ID,
        SystemAccounts.SYSTEM_ROLE,
        "Capture payment " + request.paymentId());
  }

  @Override
  @Transactional
  public void releaseHold(ReleaseRequest request) {
    Wallet wallet = findForUpdate(request.customerId());
    List<LedgerEntry> entries =
        wallet.release(request.paymentId(), request.amount(), clock.instant());
    ledgerService.append(
        entries, SystemAccounts.HOUSE_USER_ID, SystemAccounts.SYSTEM_ROLE, request.reason());
  }

  @Override
  @Transactional(readOnly = true)
  public WalletBalance getBalance(UUID customerId) {
    Wallet wallet =
        wallets
            .findByUserId(customerId)
            .orElseThrow(() -> new NotFoundException("WALLET_NOT_FOUND", "No wallet"));
    LedgerBalances balances = ledgerService.balancesFromLedger(wallet.getId());
    return new WalletBalance(wallet.getId(), balances.available(), balances.held());
  }

  private Wallet findForUpdate(UUID userId) {
    return wallets
        .findByUserIdForUpdate(userId)
        .orElseThrow(() -> new NotFoundException("WALLET_NOT_FOUND", "No wallet"));
  }

  private static Wallet requireWallet(Map<UUID, Wallet> locked, UUID userId) {
    Wallet wallet = locked.get(userId);
    if (wallet == null) {
      throw new NotFoundException("WALLET_NOT_FOUND", "No wallet for user " + userId);
    }
    return wallet;
  }
}
