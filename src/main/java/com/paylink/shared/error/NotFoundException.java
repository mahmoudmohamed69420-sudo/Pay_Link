package com.paylink.shared.error;

/** HTTP 404. */
public class NotFoundException extends PayLinkException {

    public NotFoundException(String code, String message) {
        super(code, 404, message);
    }
}
