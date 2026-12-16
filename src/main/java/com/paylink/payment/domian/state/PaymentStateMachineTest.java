package com.paylink.payment.domain.state;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.shared.contract.PaymentState;
import org.junit.jupiter.api.Test;

class PaymentStateMachineTest {

    private final PaymentStateMachine stateMachine = new PaymentStateMachine();

    @Test
    void allowsHappyPathTransitions() {
        assertDoesNotThrow(() -> {
            assertEquals(
                    PaymentState.FUNDS_HELD,
                    stateMachine.transition(PaymentState.INITIATED, PaymentState.FUNDS_HELD));
            assertEquals(
                    PaymentState.SENT_TO_BILLER,
                    stateMachine.transition(PaymentState.FUNDS_HELD, PaymentState.SENT_TO_BILLER));
            assertEquals(
                    PaymentState.COMPLETED,
                    stateMachine.transition(PaymentState.SENT_TO_BILLER, PaymentState.COMPLETED));
        });
    }

    @Test
    void blocksDirectTransitionFromUnknownToRefunded() {
        assertThrows(
                IllegalPaymentStateTransitionException.class,
                () -> stateMachine.transition(PaymentState.UNKNOWN, PaymentState.REFUNDED));
    }

    @Test
    void allowsRefundOnlyAfterConfirmedFailure() {
        assertDoesNotThrow(() -> {
            assertEquals(
                    PaymentState.FAILED,
                    stateMachine.transition(PaymentState.UNKNOWN, PaymentState.FAILED));
            assertEquals(
                    PaymentState.REFUNDED,
                    stateMachine.transition(PaymentState.FAILED, PaymentState.REFUNDED));
        });
    }

    @Test
    void blocksAnyTransitionFromTerminalStates() {
        assertThrows(
                IllegalPaymentStateTransitionException.class,
                () -> stateMachine.transition(PaymentState.COMPLETED, PaymentState.FAILED));
        assertThrows(
                IllegalPaymentStateTransitionException.class,
                () -> stateMachine.transition(PaymentState.REFUNDED, PaymentState.COMPLETED));
        assertThrows(
                IllegalPaymentStateTransitionException.class,
                () -> stateMachine.transition(PaymentState.REJECTED, PaymentState.FUNDS_HELD));
    }
}
