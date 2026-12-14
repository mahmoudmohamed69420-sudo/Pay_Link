package com.paylink.pricing.service;

import com.paylink.pricing.strategy.FeeCalculationStrategy;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.Map;

@Service
public class PricingService {
    private final Map<String, FeeCalculationStrategy> strategies;

    public PricingService(Map<String, FeeCalculationStrategy> strategies) {
        this.strategies = strategies;
    }

    public BigDecimal calculateTotalFee(BigDecimal amount, String type, BigDecimal rate, BigDecimal discount) {
        BigDecimal fee = strategies.get(type).calculate(amount, rate);
        BigDecimal finalFee = fee.subtract(discount != null ? discount : BigDecimal.ZERO);
        return finalFee.max(BigDecimal.ZERO); // Never return a negative fee
    }
}
