package com.paylink.pricing.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "fee_rules")
public class FeeRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String serviceCode;
    private String feeType; // "FIXED", "PERCENTAGE", "TIERED"
    private BigDecimal value;
    private boolean active = true;

    public String getFeeType() { return feeType; }
    public void setFeeType(String feeType) { this.feeType = feeType; }
    public BigDecimal getValue() { return value; }
    public void setValue(BigDecimal value) { this.value = value; }
}
