package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;
import java.util.Set;

public final class InitiatedState implements PaymentLifecycleState {
    @Override
    public PaymentState state() {
        return PaymentState.INITIATED;
    }

    @Override
    public Set<PaymentState> allowedTargets() {
        return Set.of(PaymentState.FUNDS_HELD, PaymentState.REJECTED);
    }
}
