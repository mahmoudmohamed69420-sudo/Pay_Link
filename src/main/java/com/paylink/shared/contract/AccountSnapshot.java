package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * What other modules may know about an account. {@code blockedUntil} is set for automatic
 * (velocity) blocks and null for manual ones. Limits come from the editable limit_config table.
 */
public record AccountSnapshot(
        UUID userId,
        UserRole role,
        VerificationLevel verificationLevel,
        AccountStatus accountStatus,
        Instant blockedUntil,
        BigDecimal dailyLimit,
        BigDecimal singlePaymentLimit) {

    /** A temporary block stops counting once {@code blockedUntil} has passed. */
    public boolean isBlockedAt(Instant at) {
        return accountStatus == AccountStatus.BLOCKED
                && (blockedUntil == null || at.isBefore(blockedUntil));
    }
}
