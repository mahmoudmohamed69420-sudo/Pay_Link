package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;
import java.util.Set;

sealed interface PaymentLifecycleState
        permits InitiatedState,
                FundsHeldState,
                SentToBillerState,
                UnknownState,
                FailedState,
                TerminalState {

    PaymentState state();

    Set<PaymentState> allowedTargets();

    default PaymentState transitionTo(PaymentState target) {
        if (target == null || !allowedTargets().contains(target)) {
            throw new IllegalPaymentStateTransitionException(state(), target);
        }
        return target;
    }
}
