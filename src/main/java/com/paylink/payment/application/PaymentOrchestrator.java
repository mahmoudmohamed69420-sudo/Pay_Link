package com.paylink.payment.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.billerintegration.factory.BillerAdapterFactory;
import com.paylink.payment.api.CurrentActor;
import com.paylink.payment.api.PayBillRequest;
import com.paylink.payment.api.PaymentResponse;
import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.domain.PaymentStatusHistoryEntity;
import com.paylink.payment.domain.state.PaymentStateMachine;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.payment.infrastructure.PaymentStatusHistoryRepository;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.FeeQuote;
import com.paylink.shared.contract.FeeRequest;
import com.paylink.shared.contract.FraudCheckRequest;
import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.HoldRequest;
import com.paylink.shared.contract.HoldResult;
import com.paylink.shared.contract.PageResponse;
import com.paylink.shared.contract.PaymentState;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.port.FraudCheckPort;
import com.paylink.shared.port.PricingPort;
import com.paylink.shared.port.WalletPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Orchestrates utility bill payments using split transactions around biller HTTP calls. */
@Service
public class PaymentOrchestrator {

  private final PaymentRepository paymentRepository;
  private final PaymentStatusHistoryRepository historyRepository;
  private final PaymentCatalogReader catalogReader;
  private final PaymentStateMachine stateMachine;
  private final FraudCheckPort fraudCheckPort;
  private final PricingPort pricingPort;
  private final WalletPort walletPort;
  private final AuditPort auditPort;
  private final BillerAdapterFactory billerAdapterFactory;
  private final PaymentFinalizationService finalizationService;
  private final TransactionTemplate transactionTemplate;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  /** Creates a payment orchestrator. */
  public PaymentOrchestrator(
      PaymentRepository paymentRepository,
      PaymentStatusHistoryRepository historyRepository,
      PaymentCatalogReader catalogReader,
      PaymentStateMachine stateMachine,
      FraudCheckPort fraudCheckPort,
      PricingPort pricingPort,
      WalletPort walletPort,
      AuditPort auditPort,
      BillerAdapterFactory billerAdapterFactory,
      PaymentFinalizationService finalizationService,
      TransactionTemplate transactionTemplate,
      ObjectMapper objectMapper,
      Clock clock) {
    this.paymentRepository = paymentRepository;
    this.historyRepository = historyRepository;
    this.catalogReader = catalogReader;
    this.stateMachine = stateMachine;
    this.fraudCheckPort = fraudCheckPort;
    this.pricingPort = pricingPort;
    this.walletPort = walletPort;
    this.auditPort = auditPort;
    this.billerAdapterFactory = billerAdapterFactory;
    this.finalizationService = finalizationService;
    this.transactionTemplate = transactionTemplate;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  /** Executes an idempotent bill payment request. */
  public PaymentResponse pay(PayBillRequest request, String idempotencyKey, CurrentActor actor) {
    if (idempotencyKey == null || idempotencyKey.isBlank()) {
      throw new PaymentValidationException(
          "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key is required");
    }
    if (request.onBehalfOfCustomerId() != null && actor.role() != UserRole.AGENT) {
      throw new ForbiddenActorException("Only AGENT accounts may pay on behalf of a customer");
    }

    String payloadHash = payloadHash(request);
    Optional<PaymentEntity> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
    if (existing.isPresent()) {
      if (!payloadHash.equals(existing.get().getRequestHash())) {
        throw new IdempotencyConflictException("Idempotency-Key reused with different payload");
      }
      return toResponse(existing.get());
    }

    PaymentCatalogReader.PaymentCatalogView catalog =
        catalogReader
            .findServiceAndInquiry(request.serviceId(), request.inquiryId())
            .orElseThrow(
                () -> new PaymentValidationException("INQUIRY_NOT_FOUND", "Inquiry not found"));
    if (!catalog.billerActive() || !catalog.serviceActive()) {
      throw new PaymentValidationException(
          "BILLER_OR_SERVICE_INACTIVE", "Biller or service is inactive");
    }
    if (catalog.inquiryExpiresAt().isBefore(clock.instant())) {
      throw new PaymentValidationException("INQUIRY_EXPIRED", "Bill inquiry has expired");
    }
    if (catalog.inquiryUserId() != null
        && !catalog.inquiryUserId().equals(actor.userId())
        && actor.role() == UserRole.CUSTOMER) {
      throw new ForbiddenActorException("Customer cannot pay another customer's inquiry");
    }

    UUID customerId =
        request.onBehalfOfCustomerId() == null ? actor.userId() : request.onBehalfOfCustomerId();
    UUID agentId = actor.role() == UserRole.AGENT ? actor.userId() : null;
    BigDecimal billAmount = catalog.billAmount().setScale(4, RoundingMode.HALF_UP);
    FeeQuote feeQuote =
        pricingPort.calculateFee(
            new FeeRequest(catalog.billerCode(), catalog.category(), billAmount, clock.instant()));
    BigDecimal feeAmount = feeQuote.serviceFee().setScale(4, RoundingMode.HALF_UP);
    BigDecimal totalAmount = billAmount.add(feeAmount).setScale(4, RoundingMode.HALF_UP);

    PaymentEntity payment;
    try {
      payment =
          transactionTemplate.execute(
              status -> {
                PaymentEntity entity =
                    PaymentEntity.initiate(
                        UUID.randomUUID(),
                        "PAY-" + UUID.randomUUID(),
                        idempotencyKey,
                        customerId,
                        agentId,
                        request.serviceId(),
                        request.inquiryId(),
                        canonicalInput(request.inputFields()),
                        billAmount,
                        feeAmount,
                        BigDecimal.ZERO,
                        totalAmount,
                        payloadHash,
                        clock.instant());
                try {
                  entity = paymentRepository.saveAndFlush(entity);
                  recordHistory(entity, null, PaymentState.INITIATED, "Payment initiated");
                } catch (DataIntegrityViolationException exception) {
                  status.setRollbackOnly();
                  throw exception;
                }

                FraudDecision fraud =
                    fraudCheckPort.check(
                        new FraudCheckRequest(customerId, totalAmount, clock.instant()));
                if (!fraud.allowed()) {
                  stateMachine.transition(entity.getCurrentStatus(), PaymentState.REJECTED);
                  recordHistory(
                      entity, PaymentState.INITIATED, PaymentState.REJECTED, fraud.message());
                  entity.setCurrentStatus(PaymentState.REJECTED);
                  paymentRepository.save(entity);
                  auditPort.record(
                      new com.paylink.shared.contract.AuditRecord(
                          actor.userId(),
                          actor.role().name(),
                          "PAYMENT_REJECTED",
                          "Payment",
                          entity.getId(),
                          "INITIATED",
                          "REJECTED",
                          fraud.message(),
                          clock.instant()));
                  return entity;
                }

                HoldResult hold =
                    walletPort.holdFunds(new HoldRequest(entity.getId(), customerId, totalAmount));
                if (!hold.held()) {
                  stateMachine.transition(entity.getCurrentStatus(), PaymentState.REJECTED);
                  recordHistory(
                      entity, PaymentState.INITIATED, PaymentState.REJECTED, hold.failureReason());
                  entity.setCurrentStatus(PaymentState.REJECTED);
                  paymentRepository.save(entity);
                  return entity;
                }

                stateMachine.transition(entity.getCurrentStatus(), PaymentState.FUNDS_HELD);
                recordHistory(
                    entity, PaymentState.INITIATED, PaymentState.FUNDS_HELD, "Funds held");
                entity.setCurrentStatus(PaymentState.FUNDS_HELD);
                stateMachine.transition(entity.getCurrentStatus(), PaymentState.SENT_TO_BILLER);
                recordHistory(
                    entity, PaymentState.FUNDS_HELD, PaymentState.SENT_TO_BILLER, "Sent to biller");
                entity.setCurrentStatus(PaymentState.SENT_TO_BILLER);

                if (agentId != null) {
                  BigDecimal commission =
                      feeAmount
                          .multiply(new BigDecimal("0.4000"))
                          .setScale(4, RoundingMode.HALF_UP);
                  entity.setAgentCommission(commission);
                }
                return paymentRepository.save(entity);
              });
    } catch (DataIntegrityViolationException exception) {
      Optional<PaymentEntity> winner = paymentRepository.findByIdempotencyKey(idempotencyKey);
      if (winner.isEmpty()) {
        throw exception;
      }
      if (!payloadHash.equals(winner.get().getRequestHash())) {
        throw new IdempotencyConflictException("Idempotency-Key reused with different payload");
      }
      return toResponse(winner.get());
    }

    if (payment.getCurrentStatus() == PaymentState.REJECTED) {
      return toResponse(payment);
    }

    BillerOutcome outcome;
    try {
      outcome =
          billerAdapterFactory
              .getAdapter(catalog.billerCode())
              .pay(
                  new BillerPayCommand(
                      payment.getPaymentReference(),
                      catalog.billerCode(),
                      request.inputFields(),
                      billAmount));
    } catch (RuntimeException exception) {
      outcome = new BillerOutcome.TimedOut();
    }

    BillerOutcome finalOutcome = outcome;
    PaymentEntity finalized =
        transactionTemplate.execute(
            status ->
                finalizationService.finalizeOutcome(
                    paymentRepository.findById(payment.getId()).orElse(payment),
                    catalog.billerCode(),
                    finalOutcome,
                    actor.userId(),
                    actor.role()));
    return toResponse(finalized);
  }

  /** Looks up a single payment by reference, scoped to owner or SUPPORT/ADMIN. */
  public PaymentResponse getByReference(String reference, CurrentActor actor) {
    PaymentEntity payment =
        paymentRepository
            .findByPaymentReference(reference)
            .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));
    if (actor.role() != UserRole.SUPPORT
        && actor.role() != UserRole.ADMIN
        && !payment.getCustomerId().equals(actor.userId())
        && (payment.getAgentId() == null || !payment.getAgentId().equals(actor.userId()))) {
      throw new PaymentNotFoundException("Payment not found");
    }
    return toResponse(payment);
  }

  /** Lists paginated payments scoped to caller (or all for SUPPORT/ADMIN). */
  public PageResponse<PaymentResponse> listPayments(int page, int size, CurrentActor actor) {
    Page<PaymentEntity> payments;
    if (actor.role() == UserRole.SUPPORT || actor.role() == UserRole.ADMIN) {
      payments = paymentRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size));
    } else {
      payments =
          paymentRepository.findByCustomerIdOrAgentIdOrderByCreatedAtDesc(
              actor.userId(), actor.userId(), PageRequest.of(page, size));
    }
    return new PageResponse<>(
        payments.getContent().stream().map(this::toResponse).toList(),
        page,
        size,
        payments.getTotalElements());
  }

  private String payloadHash(PayBillRequest request) {
    try {
      String canonical =
          objectMapper.writeValueAsString(
              Map.of(
                  "serviceId",
                  request.serviceId(),
                  "inquiryId",
                  request.inquiryId(),
                  "inputFields",
                  request.inputFields(),
                  "onBehalfOfCustomerId",
                  request.onBehalfOfCustomerId() == null
                      ? ""
                      : request.onBehalfOfCustomerId().toString()));
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException("Could not hash payment payload", exception);
    }
  }

  private String canonicalInput(Map<String, String> inputFields) {
    try {
      return objectMapper.writeValueAsString(inputFields);
    } catch (Exception exception) {
      throw new IllegalStateException("Could not serialize payment input", exception);
    }
  }

  private void recordHistory(
      PaymentEntity payment, PaymentState from, PaymentState to, String reason) {
    historyRepository.save(
        PaymentStatusHistoryEntity.record(payment.getId(), from, to, reason, clock.instant()));
  }

  private PaymentResponse toResponse(PaymentEntity payment) {
    return new PaymentResponse(
        payment.getPaymentReference(),
        payment.getCurrentStatus(),
        payment.getBillAmount().setScale(2, RoundingMode.HALF_UP),
        payment.getFeeAmount().setScale(2, RoundingMode.HALF_UP),
        payment.getTotalDebited().setScale(2, RoundingMode.HALF_UP),
        payment.getCurrentStatus() == PaymentState.COMPLETED
            ? "Payment completed"
            : "Payment " + payment.getCurrentStatus().name().toLowerCase(),
        payment.getCreatedAt());
  }
}
