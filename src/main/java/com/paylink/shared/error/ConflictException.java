package com.paylink.shared.error;

/** HTTP 409. */
public class ConflictException extends PayLinkException {

    public ConflictException(String code, String message) {
        super(code, 409, message);
    }
}
