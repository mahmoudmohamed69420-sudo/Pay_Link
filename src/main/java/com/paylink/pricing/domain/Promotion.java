package com.paylink.pricing.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "promotions")
public class Promotion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String promoCode;
    private BigDecimal discountAmount;
    private boolean active = true;

    public String getPromoCode() { return promoCode; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
}
