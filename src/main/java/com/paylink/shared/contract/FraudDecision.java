package com.paylink.shared.contract;

/** Result of the fraud chain. {@code reason} and {@code message} are null when allowed. */
public record FraudDecision(boolean allowed, FraudRejectionReason reason, String message) {

    public static FraudDecision allow() {
        return new FraudDecision(true, null, null);
    }

    public static FraudDecision reject(FraudRejectionReason reason, String message) {
        return new FraudDecision(false, reason, message);
    }
}
