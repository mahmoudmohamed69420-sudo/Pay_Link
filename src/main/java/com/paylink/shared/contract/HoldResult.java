package com.paylink.shared.contract;

/** Outcome of a hold attempt. Insufficient funds is a normal result, not an exception. */
public record HoldResult(boolean held, String failureReason) {

    public static HoldResult success() {
        return new HoldResult(true, null);
    }

    public static HoldResult insufficientFunds() {
        return new HoldResult(false, "INSUFFICIENT_FUNDS");
    }
}
