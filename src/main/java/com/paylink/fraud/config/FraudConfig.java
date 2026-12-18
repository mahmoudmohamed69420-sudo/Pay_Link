package com.paylink.fraud.config;

import com.paylink.fraud.domain.AccountBlockedRule;
import com.paylink.fraud.domain.DailyTierLimitRule;
import com.paylink.fraud.domain.FraudChain;
import com.paylink.fraud.domain.FraudPolicy;
import com.paylink.fraud.domain.SingleLimitRule;
import com.paylink.fraud.domain.VelocityRule;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the chain. The order here IS the rule order. */
@Configuration
public class FraudConfig {

    @Bean
    public FraudPolicy fraudPolicy(FraudProperties p) {
        return new FraudPolicy(
                p.minPayment(),
                p.velocityMaxPayments(),
                p.velocityWindow(),
                p.velocityBlockDuration(),
                p.dailyWindow());
    }

    @Bean
    public FraudChain fraudChain() {
        return FraudChain.of(
                List.of(
                        new AccountBlockedRule(),
                        new SingleLimitRule(),
                        new DailyTierLimitRule(),
                        new VelocityRule()));
    }
}
