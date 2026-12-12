package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Input for the fraud rule chain. */
public record FraudCheckRequest(UUID customerId, BigDecimal amount, Instant requestedAt) {}
