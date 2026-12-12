package com.paylink.catalog.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Example: 350.00 + 2.50 = 352.50. Pass {@code inquiryId} to the pay call. */
public record BillInquiryResponse(
        UUID inquiryId,
        UUID serviceId,
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalAmount,
        boolean promotionApplied,
        Instant expiresAt) {}
