package com.paylink.pricing.api;

import com.paylink.pricing.domain.FeeRuleEntity;
import com.paylink.pricing.domain.PromotionEntity;
import com.paylink.pricing.repository.FeeRuleRepository;
import com.paylink.pricing.repository.PromotionRepository;
import com.paylink.shared.contract.ServiceCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/pricing")
public class AdminPricingController {

    private final FeeRuleRepository feeRuleRepository;
    private final PromotionRepository promotionRepository;

    public AdminPricingController(
            FeeRuleRepository feeRuleRepository,
            PromotionRepository promotionRepository) {
        this.feeRuleRepository = feeRuleRepository;
        this.promotionRepository = promotionRepository;
    }

    public record FeeRuleRequest(
            ServiceCategory category,
            String strategyType,
            BigDecimal primaryValue,
            BigDecimal secondaryValue,
            BigDecimal minFee,
            BigDecimal tierThreshold,
            boolean active) {}

    public record PromotionRequest(
            String billerCode,
            Instant startsAt,
            Instant endsAt,
            boolean active) {}

    @GetMapping("/rules")
    public List<FeeRuleEntity> getAllRules() {
        return feeRuleRepository.findAll();
    }

    @PutMapping("/rules")
    public FeeRuleEntity upsertRule(@RequestBody FeeRuleRequest req) {
        FeeRuleEntity rule = feeRuleRepository.findByCategoryAndActiveTrue(req.category())
                .orElseGet(FeeRuleEntity::new);
        rule.setCategory(req.category());
        rule.setStrategyType(req.strategyType());
        rule.setPrimaryValue(req.primaryValue());
        rule.setSecondaryValue(req.secondaryValue());
        rule.setMinFee(req.minFee());
        rule.setTierThreshold(req.tierThreshold());
        rule.setActive(req.active());
        return feeRuleRepository.save(rule);
    }

    @PostMapping("/promotions")
    @ResponseStatus(HttpStatus.CREATED)
    public PromotionEntity createPromotion(@RequestBody PromotionRequest req) {
        PromotionEntity promo = new PromotionEntity();
        promo.setBillerCode(req.billerCode());
        promo.setStartsAt(req.startsAt());
        promo.setEndsAt(req.endsAt());
        promo.setActive(req.active());
        return promotionRepository.save(promo);
    }
}
