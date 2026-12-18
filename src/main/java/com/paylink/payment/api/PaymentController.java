package com.paylink.payment.api;

import com.paylink.payment.application.PaymentOrchestrator;
import com.paylink.shared.contract.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for bill payment submission and lookup endpoints. */
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

  /** Creates the payment REST controller. */
  private final PaymentOrchestrator orchestrator;

  private final CurrentActorResolver currentActorResolver;

  public PaymentController(
      PaymentOrchestrator orchestrator, CurrentActorResolver currentActorResolver) {
    this.orchestrator = orchestrator;
    this.currentActorResolver = currentActorResolver;
  }

  /** Submits an idempotent bill payment request. */
  @PostMapping
  public ResponseEntity<PaymentResponse> pay(
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @Valid @RequestBody PayBillRequest request,
      HttpServletRequest httpRequest) {
    CurrentActor actor = currentActorResolver.resolve(httpRequest);
    if (idempotencyKey == null || idempotencyKey.isBlank()) {
      throw new com.paylink.payment.application.PaymentValidationException(
          "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key is required");
    }
    return ResponseEntity.ok(orchestrator.pay(request, idempotencyKey, actor));
  }

  /** Retrieves a single payment by reference. */
  @GetMapping("/{reference}")
  public ResponseEntity<PaymentResponse> getByReference(
      @PathVariable String reference, HttpServletRequest httpRequest) {
    CurrentActor actor = currentActorResolver.resolve(httpRequest);
    return ResponseEntity.ok(orchestrator.getByReference(reference, actor));
  }

  /** Retrieves paginated payments visible to the caller. */
  @GetMapping
  public ResponseEntity<PageResponse<PaymentResponse>> listPayments(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      HttpServletRequest httpRequest) {
    CurrentActor actor = currentActorResolver.resolve(httpRequest);
    return ResponseEntity.ok(orchestrator.listPayments(page, size, actor));
  }
}
