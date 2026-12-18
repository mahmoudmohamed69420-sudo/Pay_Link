package com.paylink.fraud.config;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Values under {@code paylink.fraud} in application.yml. */
@ConfigurationProperties(prefix = "paylink.fraud")
public record FraudProperties(
        BigDecimal minPayment,
        int velocityMaxPayments,
        Duration velocityWindow,
        Duration velocityBlockDuration,
        Duration dailyWindow) {}
