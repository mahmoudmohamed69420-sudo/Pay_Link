package com.paylink.payment.api;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

/**
 * POST /api/v1/payments. The Idempotency-Key travels in the header, not here. {@code
 * onBehalfOfCustomerId} is set only when an agent pays for a walk-in customer.
 */
public record PayBillRequest(
        @NotNull UUID serviceId,
        @NotNull UUID inquiryId,
        @NotEmpty Map<String, String> inputFields,
        UUID onBehalfOfCustomerId) {}
