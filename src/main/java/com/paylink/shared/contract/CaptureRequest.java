package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Turn a hold into a final charge. The wallet also credits PayLink's fee income and, when an
 * agent is involved, the agent's commission. {@code agentWalletOwnerId} and {@code
 * agentCommission} are null for direct customer payments.
 */
public record CaptureRequest(
        UUID paymentId,
        UUID customerId,
        BigDecimal billAmount,
        BigDecimal serviceFee,
        UUID agentWalletOwnerId,
        BigDecimal agentCommission) {}
