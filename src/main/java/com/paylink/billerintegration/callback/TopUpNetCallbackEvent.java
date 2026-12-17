package com.paylink.billerintegration.callback;

import com.paylink.shared.contract.BillerOutcome;

/** Canonical event emitted when an asynchronous TopUpNet callback is received. */
public record TopUpNetCallbackEvent(
    String externalTxId, String paymentReference, BillerOutcome outcome, String rawPayload) {}
