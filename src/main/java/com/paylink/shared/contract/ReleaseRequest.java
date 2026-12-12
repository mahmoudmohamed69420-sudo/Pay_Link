package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.util.UUID;

/** Give held money back to the available balance (only after a confirmed failure). */
public record ReleaseRequest(UUID paymentId, UUID customerId, BigDecimal amount, String reason) {}
