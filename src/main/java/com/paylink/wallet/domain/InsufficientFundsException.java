package com.paylink.wallet.domain;

import com.paylink.shared.error.PayLinkException;

/** A wallet bucket does not hold enough money for the requested movement. */
public class InsufficientFundsException extends PayLinkException {

    public InsufficientFundsException(String message) {
        super("INSUFFICIENT_FUNDS", 422, message);
    }
}
