package com.paylink.fraud.domain;

import com.paylink.shared.contract.AccountSnapshot;
import com.paylink.shared.contract.FraudCheckRequest;
import java.math.BigDecimal;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Everything a rule may look at. History is passed as suppliers so a rule that is never reached
 * (because an earlier rule rejected) costs no database query.
 */
public record FraudContext(
        FraudCheckRequest request,
        AccountSnapshot account,
        FraudPolicy policy,
        Supplier<BigDecimal> dailyVolume,
        IntSupplier recentAttempts) {}
