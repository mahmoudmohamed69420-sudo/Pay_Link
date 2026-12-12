package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.time.Instant;

/** Input for fee calculation. {@code at} lets promotions be tested with a fixed date. */
public record FeeRequest(
        String billerCode, ServiceCategory category, BigDecimal billAmount, Instant at) {}
