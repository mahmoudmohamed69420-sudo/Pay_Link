package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;
import java.util.Set;

public final class FundsHeldState implements PaymentLifecycleState {
    @Override
    public PaymentState state() {
        return PaymentState.FUNDS_HELD;
    }

    @Override
    public Set<PaymentState> allowedTargets() {
        return Set.of(PaymentState.SENT_TO_BILLER, PaymentState.FAILED);
    }
}
