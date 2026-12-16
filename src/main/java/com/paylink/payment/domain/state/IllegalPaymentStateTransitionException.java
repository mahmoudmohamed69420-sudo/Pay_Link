package com.paylink.payment.domain.state;

import com.paylink.shared.contract.PaymentState;

public class IllegalPaymentStateTransitionException extends RuntimeException {
    public IllegalPaymentStateTransitionException(PaymentState from, PaymentState to) {
        super("Illegal payment state transition from " + from + " to " + to);
    }
}
