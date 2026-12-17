package com.paylink.shared.error;

/** HTTP 403. */
public class ForbiddenException extends PayLinkException {

    public ForbiddenException(String code, String message) {
        super(code, 403, message);
    }
}
