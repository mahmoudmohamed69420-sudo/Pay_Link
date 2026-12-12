package com.paylink.shared.contract;

/** Payment life cycle (brief section 2.5). Transition rules live in the State pattern, not here. */
public enum PaymentState {
    INITIATED,
    FUNDS_HELD,
    REJECTED,
    SENT_TO_BILLER,
    COMPLETED,
    FAILED,
    UNKNOWN,
    REFUNDED
}
