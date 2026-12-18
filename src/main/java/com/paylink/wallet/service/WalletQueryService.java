package com.paylink.wallet.service;

import com.paylink.shared.contract.LedgerEntryResponse;
import com.paylink.shared.contract.PageResponse;
import com.paylink.shared.error.NotFoundException;
import com.paylink.wallet.api.WalletResponse;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.Money;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.repo.LedgerEntryRepository;
import com.paylink.wallet.repo.WalletRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side of the customer's own wallet (US-03, US-05). */
@Service
public class WalletQueryService {

    static final int MAX_PAGE_SIZE = 100;

    private final WalletRepository wallets;
    private final LedgerEntryRepository ledger;
    private final Clock clock;

    public WalletQueryService(WalletRepository wallets, LedgerEntryRepository ledger, Clock clock) {
        this.wallets = wallets;
        this.ledger = ledger;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(UUID userId) {
        Wallet wallet = find(userId);
        return new WalletResponse(
                wallet.getId(),
                wallet.getCurrency(),
                Money.forApi(wallet.getAvailableBalance()),
                Money.forApi(wallet.getHeldBalance()),
                clock.instant());
    }

    /** Newest first; size is clamped to 1..100. */
    @Transactional(readOnly = true)
    public PageResponse<LedgerEntryResponse> history(UUID userId, int page, int size) {
        Wallet wallet = find(userId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<LedgerEntry> result =
                ledger.findByWalletId(
                        wallet.getId(),
                        PageRequest.of(
                                safePage,
                                safeSize,
                                Sort.by(Sort.Direction.DESC, "createdAt")
                                        .and(Sort.by(Sort.Direction.DESC, "id"))));
        return new PageResponse<>(
                result.getContent().stream().map(LedgerEntry::toResponse).toList(),
                safePage,
                safeSize,
                result.getTotalElements());
    }

    private Wallet find(UUID userId) {
        return wallets.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("WALLET_NOT_FOUND", "No wallet"));
    }
}
