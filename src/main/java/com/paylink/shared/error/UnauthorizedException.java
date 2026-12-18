package com.paylink.shared.error;

/** HTTP 401. */
public class UnauthorizedException extends PayLinkException {

    public UnauthorizedException(String code, String message) {
        super(code, 401, message);
    }
}
