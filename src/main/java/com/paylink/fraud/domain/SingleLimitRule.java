package com.paylink.fraud.domain;

import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;
import java.math.BigDecimal;

/** One payment must be at least the minimum and at most the tier's single-payment limit. */
public class SingleLimitRule extends FraudHandler {

    @Override
    protected FraudDecision check(FraudContext context) {
        BigDecimal amount = context.request().amount();
        BigDecimal min = context.policy().minPayment();
        BigDecimal max = context.account().singlePaymentLimit();
        if (amount.compareTo(min) < 0) {
            return FraudDecision.reject(
                    FraudRejectionReason.BELOW_MINIMUM,
                    "Amount " + egp(amount) + " is below the minimum payment of " + egp(min));
        }
        if (amount.compareTo(max) > 0) {
            return FraudDecision.reject(
                    FraudRejectionReason.ABOVE_SINGLE_LIMIT,
                    "Amount " + egp(amount) + " is above the single payment limit of " + egp(max));
        }
        return FraudDecision.allow();
    }
}
