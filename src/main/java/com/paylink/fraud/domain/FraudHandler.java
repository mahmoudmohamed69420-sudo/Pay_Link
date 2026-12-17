package com.paylink.fraud.domain;

import com.paylink.shared.contract.FraudDecision;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * One link in the Chain of Responsibility. A handler either rejects the payment (the chain stops)
 * or lets it pass to the next handler. Handlers only read; the service applies any consequence
 * (such as blocking the account).
 */
public abstract class FraudHandler {

    private FraudHandler next;

    /** Sets the following handler and returns it, so links can be chained fluently. */
    public FraudHandler linkTo(FraudHandler following) {
        this.next = following;
        return following;
    }

    public final FraudDecision handle(FraudContext context) {
        FraudDecision decision = check(context);
        if (!decision.allowed() || next == null) {
            return decision;
        }
        return next.handle(context);
    }

    /** Returns {@link FraudDecision#allow()} to pass the payment on, or a rejection. */
    protected abstract FraudDecision check(FraudContext context);

    protected static String egp(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString() + " EGP";
    }
}
