package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class PaymentStateMachine {

    private final Map<PaymentState, PaymentLifecycleState> handlers =
            new EnumMap<>(PaymentState.class);

    public PaymentStateMachine() {
        List.of(
                        new InitiatedState(),
                        new FundsHeldState(),
                        new SentToBillerState(),
                        new UnknownState(),
                        new FailedState(),
                        new TerminalState(PaymentState.REJECTED),
                        new TerminalState(PaymentState.COMPLETED),
                        new TerminalState(PaymentState.REFUNDED))
                .forEach(handler -> handlers.put(handler.state(), handler));
    }

    public PaymentState transition(PaymentState current, PaymentState target) {
        if (current == null) {
            throw new IllegalPaymentStateTransitionException(null, target);
        }
        return handlers.get(current).transitionTo(target);
    }
}
