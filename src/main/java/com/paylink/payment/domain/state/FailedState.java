package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;
import java.util.Set;

public final class FailedState implements PaymentLifecycleState {
    @Override
    public PaymentState state() {
        return PaymentState.FAILED;
    }

    @Override
    public Set<PaymentState> allowedTargets() {
        return Set.of(PaymentState.REFUNDED);
    }
}
