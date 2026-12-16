package com.paylink.pricing.strategy;

import com.paylink.pricing.domain.FeeRuleEntity;
import java.math.BigDecimal;

public interface FeeCalculationStrategy {

    String strategyType();

    BigDecimal calculate(BigDecimal billAmount, FeeRuleEntity rule);
}
