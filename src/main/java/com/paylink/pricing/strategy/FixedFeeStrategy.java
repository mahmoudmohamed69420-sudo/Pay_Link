package com.paylink.pricing.strategy;

import com.paylink.pricing.domain.FeeRuleEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class FixedFeeStrategy implements FeeCalculationStrategy {

    @Override
    public String strategyType() {
        return "FIXED";
    }

    @Override
    public BigDecimal calculate(BigDecimal billAmount, FeeRuleEntity rule) {
        return rule.getPrimaryValue().setScale(4, RoundingMode.HALF_UP);
    }
}
