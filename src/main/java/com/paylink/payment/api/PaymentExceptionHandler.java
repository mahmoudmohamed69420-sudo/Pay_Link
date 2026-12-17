package com.paylink.payment.api;

import com.paylink.payment.application.ForbiddenActorException;
import com.paylink.payment.application.IdempotencyConflictException;
import com.paylink.payment.application.PaymentNotFoundException;
import com.paylink.payment.application.PaymentValidationException;
import com.paylink.payment.application.UnauthorizedActorException;
import com.paylink.shared.contract.ApiError;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps payment controller exceptions to canonical {@link ApiError} responses. */
@RestControllerAdvice(assignableTypes = PaymentController.class)
public class PaymentExceptionHandler {

  @ExceptionHandler(UnauthorizedActorException.class)
  public ResponseEntity<ApiError> handleUnauthorized(UnauthorizedActorException ex) {
    return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", ex.getMessage(), List.of());
  }

  @ExceptionHandler(ForbiddenActorException.class)
  public ResponseEntity<ApiError> handleForbidden(ForbiddenActorException ex) {
    return error(HttpStatus.FORBIDDEN, "FORBIDDEN", ex.getMessage(), List.of());
  }

  @ExceptionHandler(IdempotencyConflictException.class)
  public ResponseEntity<ApiError> handleConflict(IdempotencyConflictException ex) {
    return error(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT", ex.getMessage(), List.of());
  }

  @ExceptionHandler(PaymentNotFoundException.class)
  public ResponseEntity<ApiError> handleNotFound(PaymentNotFoundException ex) {
    return error(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", ex.getMessage(), List.of());
  }

  @ExceptionHandler(PaymentValidationException.class)
  public ResponseEntity<ApiError> handlePaymentValidation(PaymentValidationException ex) {
    return error(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage(), List.of());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> handleBeanValidation(MethodArgumentNotValidException ex) {
    List<ApiError.FieldViolation> violations =
        ex.getBindingResult().getFieldErrors().stream()
            .map(err -> new ApiError.FieldViolation(err.getField(), err.getDefaultMessage()))
            .toList();
    return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid payment request", violations);
  }

  private static ResponseEntity<ApiError> error(
      HttpStatus status, String code, String message, List<ApiError.FieldViolation> violations) {
    return ResponseEntity.status(status)
        .body(new ApiError(code, message, Instant.now(), violations));
  }
}
