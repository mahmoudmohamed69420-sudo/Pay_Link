package com.paylink.fraud.domain;

import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;

/**
 * More than N payment attempts inside the window is suspicious. The attempt being checked is the
 * one after the last allowed, so it is rejected when N earlier attempts are already in the window.
 */
public class VelocityRule extends FraudHandler {

    @Override
    protected FraudDecision check(FraudContext context) {
        FraudPolicy policy = context.policy();
        int recent = context.recentAttempts().getAsInt();
        if (recent < policy.velocityMaxPayments()) {
            return FraudDecision.allow();
        }
        return FraudDecision.reject(
                FraudRejectionReason.VELOCITY_EXCEEDED,
                "More than "
                        + policy.velocityMaxPayments()
                        + " payments in "
                        + policy.velocityWindow().toSeconds()
                        + " seconds; account blocked for "
                        + policy.velocityBlockDuration().toMinutes()
                        + " minutes");
    }
}
