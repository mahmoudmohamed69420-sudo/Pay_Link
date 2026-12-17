package com.paylink.payment.application;

/** Thrown when caller authentication headers are missing or invalid (HTTP 401). */
public class UnauthorizedActorException extends RuntimeException {

  public UnauthorizedActorException(String message) {
    super(message);
  }
}
