package com.paylink.fraud.domain;

import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;

/** Rejects every payment from a blocked account (manual or velocity block). */
public class AccountBlockedRule extends FraudHandler {

    @Override
    protected FraudDecision check(FraudContext context) {
        if (!context.account().isBlockedAt(context.request().requestedAt())) {
            return FraudDecision.allow();
        }
        String message =
                context.account().blockedUntil() == null
                        ? "Account is blocked"
                        : "Account is temporarily blocked until "
                                + context.account().blockedUntil()
                                + " because of too many payment attempts";
        return FraudDecision.reject(FraudRejectionReason.ACCOUNT_BLOCKED, message);
    }
}
