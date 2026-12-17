package com.paylink.payment.application;

/** Thrown when an actor lacks permission for the requested operation (HTTP 403). */
public class ForbiddenActorException extends RuntimeException {

  public ForbiddenActorException(String message) {
    super(message);
  }
}
