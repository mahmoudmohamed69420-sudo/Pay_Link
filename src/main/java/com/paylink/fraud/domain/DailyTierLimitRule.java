package com.paylink.fraud.domain;

import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;
import java.math.BigDecimal;

/** Rolling 24 hour total (already committed plus this payment) must stay within the daily limit. */
public class DailyTierLimitRule extends FraudHandler {

    @Override
    protected FraudDecision check(FraudContext context) {
        BigDecimal used = context.dailyVolume().get();
        BigDecimal amount = context.request().amount();
        BigDecimal limit = context.account().dailyLimit();
        if (used.add(amount).compareTo(limit) <= 0) {
            return FraudDecision.allow();
        }
        return FraudDecision.reject(
                FraudRejectionReason.DAILY_LIMIT_EXCEEDED,
                "Daily limit of "
                        + egp(limit)
                        + " exceeded: "
                        + egp(used)
                        + " already used, "
                        + egp(amount)
                        + " requested");
    }
}
