package com.paylink.pricing.strategy;

import com.paylink.pricing.domain.FeeRuleEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class TieredFeeStrategy implements FeeCalculationStrategy {

    @Override
    public String strategyType() {
        return "TIERED";
    }

    @Override
    public BigDecimal calculate(BigDecimal billAmount, FeeRuleEntity rule) {
        BigDecimal threshold = rule.getTierThreshold() != null
                ? rule.getTierThreshold()
                : new BigDecimal("200.00");

        if (billAmount.compareTo(threshold) <= 0) {
            return rule.getPrimaryValue().setScale(4, RoundingMode.HALF_UP);
        }
        return rule.getSecondaryValue().setScale(4, RoundingMode.HALF_UP);
    }
}
