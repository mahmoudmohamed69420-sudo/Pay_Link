package com.paylink.shared.contract;

/** Why the fraud chain rejected a payment. */
public enum FraudRejectionReason {
    ACCOUNT_BLOCKED,
    BELOW_MINIMUM,
    ABOVE_SINGLE_LIMIT,
    DAILY_LIMIT_EXCEEDED,
    VELOCITY_EXCEEDED
}
