package com.paylink.payment.application.retry;

import java.time.Instant;
import java.util.UUID;

/** One due UNKNOWN-payment status retry. */
public record RetryUnknownPaymentCommand(
    UUID paymentId,
    String paymentReference,
    String billerCode,
    int attemptNumber,
    Instant scheduledAt) {}
