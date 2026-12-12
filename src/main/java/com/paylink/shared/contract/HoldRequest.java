package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.util.UUID;

/** Ask the wallet to move money from available to held for one payment. */
public record HoldRequest(UUID paymentId, UUID customerId, BigDecimal amount) {}
