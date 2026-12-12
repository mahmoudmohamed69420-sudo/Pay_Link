package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Published after a payment reaches Completed, Failed or Refunded. Notifications and audit
 * listen for it; the payment itself never waits for them.
 */
public record PaymentOutcomeEvent(
        UUID paymentId,
        String paymentReference,
        UUID customerId,
        String billerCode,
        PaymentState finalState,
        BigDecimal totalAmount,
        String reason,
        Instant occurredAt) {}
