package com.paylink.payment.application;

/** Thrown when biller/service/inquiry pre-conditions fail (HTTP 400). */
public class PaymentValidationException extends RuntimeException {

  private final String errorCode;

  /** Creates a validation exception with an explicit machine-readable error code. */
  public PaymentValidationException(String errorCode, String message) {
    super(message);
    this.errorCode = errorCode;
  }

  public String getErrorCode() {
    return errorCode;
  }
}
