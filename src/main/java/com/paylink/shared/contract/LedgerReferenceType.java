package com.paylink.shared.contract;

/** Business event that produced a ledger entry. */
public enum LedgerReferenceType {
    TOPUP,
    PAYMENT_HOLD,
    PAYMENT_RELEASE,
    PAYMENT_CAPTURE,
    FEE_INCOME,
    AGENT_COMMISSION,
    REFUND
}
