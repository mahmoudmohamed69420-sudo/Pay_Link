package com.paylink.wallet.api;

import com.paylink.shared.contract.TopUpMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/** POST /api/v1/wallets/me/topups. {@code agentId} is only used for AGENT_CASH. */
public record TopUpRequest(
        @NotNull TopUpMethod method,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 2) BigDecimal amount,
        UUID agentId) {}
