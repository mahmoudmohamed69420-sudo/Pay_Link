package com.paylink.pricing;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.paylink.pricing.domain.PromotionEntity;
import com.paylink.pricing.repository.FeeRuleRepository;
import com.paylink.pricing.repository.PromotionRepository;
import com.paylink.pricing.service.PricingService;
import com.paylink.pricing.strategy.FixedFeeStrategy;
import com.paylink.pricing.strategy.PercentageFeeStrategy;
import com.paylink.pricing.strategy.TieredFeeStrategy;
import com.paylink.shared.contract.FeeQuote;
import com.paylink.shared.contract.FeeRequest;
import com.paylink.shared.contract.ServiceCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PricingStrategyTest {

    @Mock
    private FeeRuleRepository feeRuleRepository;

    @Mock
    private PromotionRepository promotionRepository;

    private PricingService pricingService;

    @BeforeEach
    void setUp() {
        pricingService = new PricingService(
                feeRuleRepository,
                promotionRepository,
                List.of(new FixedFeeStrategy(), new PercentageFeeStrategy(), new TieredFeeStrategy()));
    }

    // US-10: Fixed 2.50 EGP for Electricity & Water
    @Test
    void shouldApplyFixedFeeForElectricityAndWater() {
        when(promotionRepository.findActivePromotion(any(), any())).thenReturn(Optional.empty());
        when(feeRuleRepository.findByCategoryAndActiveTrue(ServiceCategory.ELECTRICITY))
                .thenReturn(Optional.empty());

        FeeQuote quote = pricingService.calculateFee(
                new FeeRequest("ELECTRO_CO", ServiceCategory.ELECTRICITY, new BigDecimal("350.00"), Instant.now()));

        assertEquals(0, new BigDecimal("350.0000").compareTo(quote.billAmount()));
        assertEquals(0, new BigDecimal("2.5000").compareTo(quote.serviceFee()));
        assertEquals(0, new BigDecimal("352.5000").compareTo(quote.totalAmount()));
        assertFalse(quote.promotionApplied());
    }

    // US-10: Mobile 1.5% with 1.00 EGP minimum floor
    @Test
    void shouldEnforceMinimumFeeFloorForSmallMobileTopUp() {
        when(promotionRepository.findActivePromotion(any(), any())).thenReturn(Optional.empty());
        when(feeRuleRepository.findByCategoryAndActiveTrue(ServiceCategory.MOBILE_TOPUP))
                .thenReturn(Optional.empty());

        // 1.5% of 50.00 = 0.75 EGP -> must round up to 1.0000 EGP minimum
        FeeQuote smallTopUp = pricingService.calculateFee(
                new FeeRequest("TOPUP_NET", ServiceCategory.MOBILE_TOPUP, new BigDecimal("50.00"), Instant.now()));
        assertEquals(0, new BigDecimal("1.0000").compareTo(smallTopUp.serviceFee()));
        assertEquals(0, new BigDecimal("51.0000").compareTo(smallTopUp.totalAmount()));

        // 1.5% of 200.00 = 3.0000 EGP -> above minimum floor
        FeeQuote largeTopUp = pricingService.calculateFee(
                new FeeRequest("TOPUP_NET", ServiceCategory.MOBILE_TOPUP, new BigDecimal("200.00"), Instant.now()));
        assertEquals(0, new BigDecimal("3.0000").compareTo(largeTopUp.serviceFee()));
        assertEquals(0, new BigDecimal("203.0000").compareTo(largeTopUp.totalAmount()));
    }

    // US-10: Tiered Internet fee (2.00 EGP <= 200 EGP, 4.00 EGP > 200 EGP)
    @Test
    void shouldApplyTieredFeeForInternet() {
        when(promotionRepository.findActivePromotion(any(), any())).thenReturn(Optional.empty());
        when(feeRuleRepository.findByCategoryAndActiveTrue(ServiceCategory.INTERNET))
                .thenReturn(Optional.empty());

        FeeQuote lowerTier = pricingService.calculateFee(
                new FeeRequest("NET_CO", ServiceCategory.INTERNET, new BigDecimal("200.00"), Instant.now()));
        assertEquals(0, new BigDecimal("2.0000").compareTo(lowerTier.serviceFee()));

        FeeQuote upperTier = pricingService.calculateFee(
                new FeeRequest("NET_CO", ServiceCategory.INTERNET, new BigDecimal("200.01"), Instant.now()));
        assertEquals(0, new BigDecimal("4.0000").compareTo(upperTier.serviceFee()));
    }

    // US-10: Active promotion overrides fee to 0.0000 EGP
    @Test
    void shouldOverrideFeeToZeroWhenPromotionIsActive() {
        Instant now = Instant.now();
        PromotionEntity promo = new PromotionEntity();
        promo.setBillerCode("ELECTRO_CO");
        promo.setActive(true);

        when(promotionRepository.findActivePromotion(eq("ELECTRO_CO"), eq(now)))
                .thenReturn(Optional.of(promo));

        FeeQuote quote = pricingService.calculateFee(
                new FeeRequest("ELECTRO_CO", ServiceCategory.ELECTRICITY, new BigDecimal("350.00"), now));

        assertEquals(0, BigDecimal.ZERO.compareTo(quote.serviceFee()));
        assertEquals(0, new BigDecimal("350.0000").compareTo(quote.totalAmount()));
        assertTrue(quote.promotionApplied());
    }

    // US-11 & NFR-06: 40% agent commission exact math
    @Test
    void shouldCalculateExactFortyPercentAgentCommission() {
        BigDecimal commission = pricingService.calculateAgentCommission(new BigDecimal("2.5000"));
        assertEquals(0, new BigDecimal("1.0000").compareTo(commission));

        BigDecimal zeroCommission = pricingService.calculateAgentCommission(BigDecimal.ZERO);
        assertEquals(0, BigDecimal.ZERO.compareTo(zeroCommission));
    }
}
