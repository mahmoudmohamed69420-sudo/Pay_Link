package com.paylink.shared.error;

/**
 * Base class of every expected business error. It carries a stable machine code and an HTTP status
 * (as a plain int so domain code stays free of web types); the web layer turns it into an {@code
 * ApiError}.
 */
public class PayLinkException extends RuntimeException {

    private final String code;
    private final int httpStatus;

    public PayLinkException(String code, int httpStatus, String message) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public String getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
