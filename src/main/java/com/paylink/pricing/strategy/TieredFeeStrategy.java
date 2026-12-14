package com.paylink.pricing.strategy;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component("TIERED")
public class TieredFeeStrategy implements FeeCalculationStrategy {
    @Override
    public BigDecimal calculate(BigDecimal amount, BigDecimal ruleValue) {
        if (amount.compareTo(BigDecimal.valueOf(100)) <= 0) {
            return BigDecimal.valueOf(1.50);
        }
        return ruleValue;
    }
}
