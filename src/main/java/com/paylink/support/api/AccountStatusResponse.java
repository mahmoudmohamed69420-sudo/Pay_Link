package com.paylink.support.api;

import com.paylink.shared.contract.AccountStatus;
import java.time.Instant;
import java.util.UUID;

/** {@code blockedUntil} is set for automatic velocity blocks and null for manual ones. */
public record AccountStatusResponse(
        UUID userId,
        AccountStatus accountStatus,
        Instant blockedUntil,
        String reason,
        UUID changedBy,
        Instant changedAt) {}
