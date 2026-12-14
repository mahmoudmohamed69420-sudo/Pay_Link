package com.paylink.pricing.strategy;

import java.math.BigDecimal;

public interface FeeCalculationStrategy {
    BigDecimal calculate(BigDecimal amount, BigDecimal ruleValue);
}
