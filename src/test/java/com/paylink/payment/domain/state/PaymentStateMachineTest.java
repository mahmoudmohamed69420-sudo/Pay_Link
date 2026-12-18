package com.paylink.payment.domain.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.shared.contract.PaymentState;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PaymentStateMachineTest {

    private static final Map<PaymentState, Set<PaymentState>> EXPECTED_TRANSITIONS =
            Map.of(
                    PaymentState.INITIATED,
                            Set.of(PaymentState.FUNDS_HELD, PaymentState.REJECTED),
                    PaymentState.FUNDS_HELD,
                            Set.of(PaymentState.SENT_TO_BILLER, PaymentState.FAILED),
                    PaymentState.SENT_TO_BILLER,
                            Set.of(
                                    PaymentState.COMPLETED,
                                    PaymentState.FAILED,
                                    PaymentState.UNKNOWN),
                    PaymentState.UNKNOWN, Set.of(PaymentState.COMPLETED, PaymentState.FAILED),
                    PaymentState.FAILED, Set.of(PaymentState.REFUNDED),
                    PaymentState.REJECTED, Set.of(),
                    PaymentState.COMPLETED, Set.of(),
                    PaymentState.REFUNDED, Set.of());

    private final PaymentStateMachine stateMachine = new PaymentStateMachine();

    static Stream<Arguments> allStatePairs() {
        return Stream.of(PaymentState.values())
                .flatMap(
                        from ->
                                Stream.of(PaymentState.values())
                                        .map(
                                                to ->
                                                        Arguments.of(
                                                                from,
                                                                to,
                                                                EXPECTED_TRANSITIONS
                                                                        .get(from)
                                                                        .contains(to))));
    }

    @ParameterizedTest(name = "{0} -> {1} (allowed={2})")
    @MethodSource("allStatePairs")
    void enforcesTransitionMatrix(PaymentState from, PaymentState to, boolean allowed) {
        if (allowed) {
            assertEquals(to, stateMachine.transition(from, to));
        } else {
            assertThrows(
                    IllegalPaymentStateTransitionException.class,
                    () -> stateMachine.transition(from, to));
        }
    }

    @Test
    void rejectsNullStates() {
        assertThrows(
                IllegalPaymentStateTransitionException.class,
                () -> stateMachine.transition(null, PaymentState.INITIATED));
        assertThrows(
                IllegalPaymentStateTransitionException.class,
                () -> stateMachine.transition(PaymentState.INITIATED, null));
    }
}
