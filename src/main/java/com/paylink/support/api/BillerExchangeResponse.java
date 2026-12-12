package com.paylink.support.api;

import java.time.Instant;

/** A raw biller reply or callback, kept so support can see exactly what the biller said. */
public record BillerExchangeResponse(
        String source, String externalTxId, String rawPayload, Instant receivedAt) {}
