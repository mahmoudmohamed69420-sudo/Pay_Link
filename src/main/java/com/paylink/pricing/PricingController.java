package com.paylink.pricing;

import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/admin/pricing")
public class PricingController {
    @PostMapping("/rules")
    public String updateFeeRule(@RequestParam String type, @RequestParam BigDecimal value) {
        return "Updated rule " + type + " to " + value;
    }

    @PostMapping("/promotions")
    public String createPromo(@RequestParam String code, @RequestParam BigDecimal discount) {
        return "Created promo " + code + " with discount " + discount;
    }
}
