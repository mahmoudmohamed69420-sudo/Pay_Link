package com.paylink.fraud.domain;

import com.paylink.shared.contract.FraudDecision;
import java.util.List;

/** The assembled chain. Order matters: cheap and decisive rules first. */
public final class FraudChain {

    private final FraudHandler head;

    private FraudChain(FraudHandler head) {
        this.head = head;
    }

    /** Links the handlers in the given order. At least one handler is required. */
    public static FraudChain of(List<FraudHandler> handlers) {
        if (handlers.isEmpty()) {
            throw new IllegalArgumentException("A fraud chain needs at least one rule");
        }
        for (int i = 0; i < handlers.size() - 1; i++) {
            handlers.get(i).linkTo(handlers.get(i + 1));
        }
        return new FraudChain(handlers.get(0));
    }

    public FraudDecision evaluate(FraudContext context) {
        return head.handle(context);
    }
}
