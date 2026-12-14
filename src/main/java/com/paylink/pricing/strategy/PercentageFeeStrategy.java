package com.paylink.pricing.strategy;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component("PERCENTAGE")
public class PercentageFeeStrategy implements FeeCalculationStrategy {
    @Override
    public BigDecimal calculate(BigDecimal amount, BigDecimal ruleValue) {
        return amount.multiply(ruleValue).divide(BigDecimal.valueOf(100));
    }
}
