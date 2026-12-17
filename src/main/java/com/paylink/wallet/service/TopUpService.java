package com.paylink.wallet.service;

import com.paylink.shared.contract.LedgerReferenceType;
import com.paylink.shared.contract.TopUpMethod;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.error.BadRequestException;
import com.paylink.shared.error.ForbiddenException;
import com.paylink.shared.error.NotFoundException;
import com.paylink.shared.web.CurrentUser;
import com.paylink.wallet.api.TopUpRequest;
import com.paylink.wallet.api.TopUpResponse;
import com.paylink.wallet.domain.LedgerEntry;
import com.paylink.wallet.domain.Money;
import com.paylink.wallet.domain.TopUp;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.repo.TopUpRepository;
import com.paylink.wallet.repo.UserRepository;
import com.paylink.wallet.repo.WalletRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Wallet top-up by simulated card or agent cash (US-04). */
@Service
public class TopUpService {

    private final UserRepository users;
    private final WalletRepository wallets;
    private final TopUpRepository topUps;
    private final LedgerService ledger;
    private final Clock clock;

    public TopUpService(
            UserRepository users,
            WalletRepository wallets,
            TopUpRepository topUps,
            LedgerService ledger,
            Clock clock) {
        this.users = users;
        this.wallets = wallets;
        this.topUps = topUps;
        this.ledger = ledger;
        this.clock = clock;
    }

    @Transactional
    public TopUpResponse topUp(CurrentUser caller, TopUpRequest request) {
        caller.requireRole(UserRole.CUSTOMER, UserRole.AGENT);
        Instant now = clock.instant();
        UserAccount user =
                users.findById(caller.id())
                        .orElseThrow(() -> new NotFoundException("USER_NOT_FOUND", "No user"));
        if (user.isBlockedAt(now)) {
            throw new ForbiddenException("ACCOUNT_BLOCKED", "A blocked account cannot top up");
        }
        BigDecimal amount = Money.positive(request.amount());
        UUID agentId = checkAgent(request, now);

        Wallet wallet =
                wallets.findByUserIdForUpdate(caller.id())
                        .orElseThrow(() -> new NotFoundException("WALLET_NOT_FOUND", "No wallet"));
        TopUp topUp =
                topUps.save(TopUp.completed(wallet.getId(), request.method(), agentId, amount, now));
        LedgerEntry entry = wallet.credit(LedgerReferenceType.TOPUP, topUp.getId(), amount, now);
        String why =
                "Top-up by "
                        + request.method()
                        + (agentId == null ? "" : " via agent " + agentId);
        ledger.append(List.of(entry), caller.id(), caller.role().name(), why);
        return new TopUpResponse(
                topUp.getId(),
                topUp.getMethod(),
                Money.forApi(amount),
                topUp.getStatus(),
                Money.forApi(wallet.getAvailableBalance()),
                now);
    }

    /** Cash top-ups name an active agent; card top-ups must not. */
    private UUID checkAgent(TopUpRequest request, Instant now) {
        if (request.method() == TopUpMethod.SIMULATED_CARD) {
            if (request.agentId() != null) {
                throw new BadRequestException(
                        "AGENT_NOT_ALLOWED", "agentId is only used for AGENT_CASH top-ups");
            }
            return null;
        }
        if (request.agentId() == null) {
            throw new BadRequestException("AGENT_REQUIRED", "AGENT_CASH needs an agentId");
        }
        UserAccount agent =
                users.findById(request.agentId())
                        .filter(a -> a.getRole() == UserRole.AGENT)
                        .orElseThrow(
                                () -> new NotFoundException("AGENT_NOT_FOUND", "No such agent"));
        if (agent.isBlockedAt(now)) {
            throw new ForbiddenException("AGENT_BLOCKED", "This agent is blocked");
        }
        return agent.getId();
    }
}
