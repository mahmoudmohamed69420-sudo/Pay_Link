package com.paylink.pricing.service;

import com.paylink.pricing.domain.FeeRuleEntity;
import com.paylink.pricing.repository.FeeRuleRepository;
import com.paylink.pricing.repository.PromotionRepository;
import com.paylink.pricing.strategy.FeeCalculationStrategy;
import com.paylink.shared.contract.FeeQuote;
import com.paylink.shared.contract.FeeRequest;
import com.paylink.shared.contract.ServiceCategory;
import com.paylink.shared.port.PricingPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Evaluates active promotions and DB-driven fee strategies (Fixed, Percentage, Tiered)
 * using BigDecimal HALF_UP precision.
 */

@Service
public class PricingService implements PricingPort {

    private static final BigDecimal AGENT_COMMISSION_RATE = new BigDecimal("0.40");

    private final FeeRuleRepository feeRuleRepository;
    private final PromotionRepository promotionRepository;
    private final Map<String, FeeCalculationStrategy> strategiesByType;

    public PricingService(
            FeeRuleRepository feeRuleRepository,
            PromotionRepository promotionRepository,
            List<FeeCalculationStrategy> strategies) {
        this.feeRuleRepository = feeRuleRepository;
        this.promotionRepository = promotionRepository;
        this.strategiesByType = strategies.stream()
                .collect(Collectors.toMap(FeeCalculationStrategy::strategyType, Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public FeeQuote calculateFee(FeeRequest request) {
        BigDecimal billAmount = request.billAmount().setScale(4, RoundingMode.HALF_UP);
        Instant effectiveTime = request.at() != null ? request.at() : Instant.now();

        // 1. Check active promotion window override (0.0000 EGP fee)
        boolean hasActivePromo = request.billerCode() != null
                && promotionRepository.findActivePromotion(request.billerCode(), effectiveTime).isPresent();

        if (hasActivePromo) {
            BigDecimal zeroFee = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            return new FeeQuote(billAmount, zeroFee, billAmount, true);
        }

        // 2. Load DB-driven rule (with safe default fallback if DB table isn't seeded yet)
        FeeRuleEntity rule = feeRuleRepository.findByCategoryAndActiveTrue(request.category())
                .orElseGet(() -> defaultRuleFor(request.category()));

        FeeCalculationStrategy strategy = strategiesByType.get(rule.getStrategyType());
        if (strategy == null) {
            throw new IllegalStateException("Unsupported fee strategy: " + rule.getStrategyType());
        }

        BigDecimal serviceFee = strategy.calculate(billAmount, rule).setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalAmount = billAmount.add(serviceFee).setScale(4, RoundingMode.HALF_UP);

        return new FeeQuote(billAmount, serviceFee, totalAmount, false);
    }

    @Override
    public BigDecimal calculateAgentCommission(BigDecimal serviceFee) {
        if (serviceFee == null || serviceFee.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return serviceFee.multiply(AGENT_COMMISSION_RATE).setScale(4, RoundingMode.HALF_UP);
    }

    private FeeRuleEntity defaultRuleFor(ServiceCategory category) {
        FeeRuleEntity rule = new FeeRuleEntity();
        rule.setCategory(category);
        switch (category) {
            case ELECTRICITY, WATER -> {
                rule.setStrategyType("FIXED");
                rule.setPrimaryValue(new BigDecimal("2.5000"));
            }
            case MOBILE_TOPUP -> {
                rule.setStrategyType("PERCENTAGE");
                rule.setPrimaryValue(new BigDecimal("1.5000"));
                rule.setMinFee(new BigDecimal("1.0000"));
            }
            case INTERNET -> {
                rule.setStrategyType("TIERED");
                rule.setPrimaryValue(new BigDecimal("2.0000"));
                rule.setSecondaryValue(new BigDecimal("4.0000"));
                rule.setTierThreshold(new BigDecimal("200.0000"));
            }
        }
        return rule;
    }
}
