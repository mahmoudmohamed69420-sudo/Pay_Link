package com.paylink.shared.contract;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Payment request to a biller. {@code paymentReference} is the unique reference the biller uses
 * to deduplicate. {@code amountEgp} is in pounds; adapters convert to piasters when they need to
 * (ElectroCo v2).
 */
public record BillerPayCommand(
        String paymentReference,
        String billerCode,
        Map<String, String> inputFields,
        BigDecimal amountEgp) {}
