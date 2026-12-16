package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;
import java.util.Set;

public final class UnknownState implements PaymentLifecycleState {
    @Override
    public PaymentState state() {
        return PaymentState.UNKNOWN;
    }

    @Override
    public Set<PaymentState> allowedTargets() {
        return Set.of(PaymentState.COMPLETED, PaymentState.FAILED);
    }
}
