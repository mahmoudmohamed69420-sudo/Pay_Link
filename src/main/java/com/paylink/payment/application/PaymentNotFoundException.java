package com.paylink.payment.application;

/** Thrown when a requested payment reference does not exist (HTTP 404). */
public class PaymentNotFoundException extends RuntimeException {

  public PaymentNotFoundException(String message) {
    super(message);
  }
}
