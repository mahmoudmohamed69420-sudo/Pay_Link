package com.paylink.wallet.api;

import com.paylink.shared.contract.TopUpMethod;
import com.paylink.shared.contract.TopUpStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TopUpResponse(
        UUID topUpId,
        TopUpMethod method,
        BigDecimal amount,
        TopUpStatus status,
        BigDecimal newAvailableBalance,
        Instant createdAt) {}
