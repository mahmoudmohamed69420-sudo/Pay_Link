package com.paylink.payment.api;

import com.paylink.shared.contract.PaymentState;
import java.math.BigDecimal;
import java.time.Instant;

/** A duplicate Idempotency-Key returns the same body as the first call. */
public record PaymentResponse(
        String reference,
        PaymentState status,
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalAmount,
        String message,
        Instant createdAt) {}
