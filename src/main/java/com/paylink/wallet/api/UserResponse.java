package com.paylink.wallet.api;

import com.paylink.shared.contract.AccountStatus;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.contract.VerificationLevel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Never includes the password hash. */
public record UserResponse(
        UUID userId,
        String phoneNumber,
        String email,
        UserRole role,
        VerificationLevel verificationLevel,
        AccountStatus accountStatus,
        UUID walletId,
        BigDecimal dailyLimit,
        Instant createdAt) {}
