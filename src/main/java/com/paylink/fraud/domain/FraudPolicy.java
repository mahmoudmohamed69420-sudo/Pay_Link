package com.paylink.fraud.domain;

import java.math.BigDecimal;
import java.time.Duration;

/** The numbers the rules use, supplied from configuration rather than written into the rules. */
public record FraudPolicy(
        BigDecimal minPayment,
        int velocityMaxPayments,
        Duration velocityWindow,
        Duration velocityBlockDuration,
        Duration dailyWindow) {}
