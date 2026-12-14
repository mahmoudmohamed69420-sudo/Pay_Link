package com.paylink.pricing.strategy;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component("FIXED")
public class FixedFeeStrategy implements FeeCalculationStrategy {
    @Override
    public BigDecimal calculate(BigDecimal amount, BigDecimal ruleValue) {
        return ruleValue;
    }
}
