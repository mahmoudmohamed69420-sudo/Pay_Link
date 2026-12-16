package com.paylink.pricing.strategy;

import com.paylink.pricing.domain.FeeRuleEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class PercentageFeeStrategy implements FeeCalculationStrategy {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    @Override
    public String strategyType() {
        return "PERCENTAGE";
    }

    @Override
    public BigDecimal calculate(BigDecimal billAmount, FeeRuleEntity rule) {
        BigDecimal rawFee = billAmount
                .multiply(rule.getPrimaryValue())
                .divide(HUNDRED, 4, RoundingMode.HALF_UP);

        BigDecimal minFee = rule.getMinFee() != null
                ? rule.getMinFee().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

        return rawFee.max(minFee);
    }
}
