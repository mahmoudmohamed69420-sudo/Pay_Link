package com.paylink.payment.application;

/** Thrown when an {@code Idempotency-Key} is reused with a different request payload (HTTP 409). */
public class IdempotencyConflictException extends RuntimeException {

  public IdempotencyConflictException(String message) {
    super(message);
  }
}
