package com.paylink.wallet.service;

import com.paylink.shared.contract.AccountSnapshot;
import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.error.BadRequestException;
import com.paylink.shared.error.NotFoundException;
import com.paylink.shared.port.AccountPort;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.util.AuditJson;
import com.paylink.wallet.domain.AccountBlockHistory;
import com.paylink.wallet.domain.LimitConfig;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.repo.BlockHistoryRepository;
import com.paylink.wallet.repo.LimitConfigRepository;
import com.paylink.wallet.repo.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Account lookup and block/unblock for other modules (fraud and support). */
@Service
public class AccountService implements AccountPort {

    private final UserRepository users;
    private final LimitConfigRepository limits;
    private final BlockHistoryRepository history;
    private final AuditPort audit;
    private final Clock clock;

    public AccountService(
            UserRepository users,
            LimitConfigRepository limits,
            BlockHistoryRepository history,
            AuditPort audit,
            Clock clock) {
        this.users = users;
        this.limits = limits;
        this.history = history;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccountSnapshot> find(UUID userId) {
        return users.findById(userId).map(this::snapshot);
    }

    @Override
    @Transactional
    public Optional<AccountSnapshot> findForUpdate(UUID userId) {
        return users.findByIdForUpdate(userId).map(this::snapshot);
    }

    @Override
    @Transactional
    public AccountSnapshot block(
            UUID userId, Instant until, String reason, UUID actorId, String actorRole) {
        requireReason(reason);
        UserAccount user = lock(userId);
        Instant now = clock.instant();
        String before = state(user, now);
        user.block(until, now);
        history.save(AccountBlockHistory.opened(userId, actorId, reason, now, until));
        audit.record(
                new AuditRecord(
                        actorId,
                        actorRole,
                        "ACCOUNT_BLOCKED",
                        "User",
                        userId,
                        before,
                        state(user, now),
                        reason,
                        now));
        return snapshot(user);
    }

    @Override
    @Transactional
    public AccountSnapshot unblock(UUID userId, String reason, UUID actorId, String actorRole) {
        requireReason(reason);
        UserAccount user = lock(userId);
        Instant now = clock.instant();
        String before = state(user, now);
        user.unblock(now);
        for (AccountBlockHistory open : history.findByUserIdAndUnblockedAtIsNull(userId)) {
            open.close(actorId, reason, now);
        }
        audit.record(
                new AuditRecord(
                        actorId,
                        actorRole,
                        "ACCOUNT_UNBLOCKED",
                        "User",
                        userId,
                        before,
                        state(user, now),
                        reason,
                        now));
        return snapshot(user);
    }

    private UserAccount lock(UUID userId) {
        return users.findByIdForUpdate(userId)
                .orElseThrow(
                        () -> new NotFoundException("USER_NOT_FOUND", "No user with id " + userId));
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("REASON_REQUIRED", "A documented reason is required");
        }
    }

    private static String state(UserAccount user, Instant now) {
        return AuditJson.of(
                "status", user.effectiveStatus(now), "blockedUntil", user.getBlockedUntil());
    }

    private AccountSnapshot snapshot(UserAccount user) {
        LimitConfig limit =
                limits.findByVerificationLevel(user.getVerificationLevel())
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "No limit_config row for "
                                                        + user.getVerificationLevel()));
        return new AccountSnapshot(
                user.getId(),
                user.getRole(),
                user.getVerificationLevel(),
                user.getAccountStatus(),
                user.getBlockedUntil(),
                limit.getDailyPaymentLimit(),
                limit.getSinglePaymentLimit());
    }
}
