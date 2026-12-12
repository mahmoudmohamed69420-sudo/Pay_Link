package com.paylink.shared.contract;

import java.math.BigDecimal;

/** What the customer will pay: bill + fee = total. */
public record FeeQuote(
        BigDecimal billAmount,
        BigDecimal serviceFee,
        BigDecimal totalAmount,
        boolean promotionApplied) {}
