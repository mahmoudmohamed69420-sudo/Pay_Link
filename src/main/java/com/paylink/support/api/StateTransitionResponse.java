package com.paylink.support.api;

import com.paylink.shared.contract.PaymentState;
import java.time.Instant;

/** One row of PAYMENT_STATUS_HISTORY. {@code fromState} is null for the first entry. */
public record StateTransitionResponse(
        PaymentState fromState, PaymentState toState, String reason, Instant changedAt) {}
