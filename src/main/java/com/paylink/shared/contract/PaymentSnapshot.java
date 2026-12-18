package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read model of a payment for support. Provided by the payment module via PaymentLookupPort. */
public record PaymentSnapshot(
        UUID paymentId,
        String reference,
        UUID customerId,
        String billerCode,
        PaymentState state,
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalDebited,
        List<Transition> transitions,
        List<BillerExchange> billerExchanges) {

    /** One row of the payment status history. {@code from} is null for the first row. */
    public record Transition(PaymentState from, PaymentState to, String reason, Instant at) {}

    /** A raw biller reply or callback. */
    public record BillerExchange(
            String source, String externalTxId, String rawPayload, Instant receivedAt) {}
}
