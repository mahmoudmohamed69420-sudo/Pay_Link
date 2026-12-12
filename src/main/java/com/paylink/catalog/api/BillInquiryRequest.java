package com.paylink.catalog.api;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

/** POST /api/v1/inquiries. */
public record BillInquiryRequest(
        @NotNull UUID serviceId, @NotEmpty Map<String, String> inputFields) {}
