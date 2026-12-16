package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;
import java.util.Set;

public final class TerminalState implements PaymentLifecycleState {
    private final PaymentState terminal;

    public TerminalState(PaymentState terminal) {
        this.terminal = terminal;
    }

    @Override
    public PaymentState state() {
        return terminal;
    }

    @Override
    public Set<PaymentState> allowedTargets() {
        return Set.of();
    }
}
