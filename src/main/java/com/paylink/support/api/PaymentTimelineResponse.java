package com.paylink.support.api;

import com.paylink.shared.contract.LedgerEntryResponse;
import com.paylink.shared.contract.PaymentState;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** GET /api/v1/support/payments/{reference}: the full history of one payment. */
public record PaymentTimelineResponse(
        String paymentReference,
        UUID customerId,
        String billerCode,
        PaymentState currentState,
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalDebited,
        List<StateTransitionResponse> transitions,
        List<BillerExchangeResponse> billerExchanges,
        List<LedgerEntryResponse> ledgerEntries) {}
