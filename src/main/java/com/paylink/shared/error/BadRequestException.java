package com.paylink.shared.error;

/** HTTP 400. */
public class BadRequestException extends PayLinkException {

    public BadRequestException(String code, String message) {
        super(code, 400, message);
    }
}
