package com.paylink.payment.application;

import com.paylink.payment.application.retry.RetryProperties;
import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.domain.PaymentStatusHistoryEntity;
import com.paylink.payment.domain.state.PaymentStateMachine;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.payment.infrastructure.PaymentStatusHistoryRepository;
import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.CaptureRequest;
import com.paylink.shared.contract.PaymentOutcomeEvent;
import com.paylink.shared.contract.PaymentState;
import com.paylink.shared.contract.ReleaseRequest;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.port.WalletPort;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Shared Phase-2 payment outcome finalizer reusable by orchestration, callbacks, and retry workers.
 */
@Service
public class PaymentFinalizationService {

  private final PaymentRepository paymentRepository;
  private final PaymentStatusHistoryRepository historyRepository;
  private final PaymentStateMachine stateMachine;
  private final WalletPort walletPort;
  private final AuditPort auditPort;
  private final ApplicationEventPublisher eventPublisher;
  private final Clock clock;
  private final RetryProperties retryProperties;

  /** Creates a payment finalization service. */
  @Autowired
  public PaymentFinalizationService(
      PaymentRepository paymentRepository,
      PaymentStatusHistoryRepository historyRepository,
      PaymentStateMachine stateMachine,
      WalletPort walletPort,
      AuditPort auditPort,
      ApplicationEventPublisher eventPublisher,
      Clock clock,
      RetryProperties retryProperties) {
    this.paymentRepository = paymentRepository;
    this.historyRepository = historyRepository;
    this.stateMachine = stateMachine;
    this.walletPort = walletPort;
    this.auditPort = auditPort;
    this.eventPublisher = eventPublisher;
    this.clock = clock;
    this.retryProperties = retryProperties;
  }

  /** Creates a finalizer with standard retry delays for direct unit-test construction. */
  public PaymentFinalizationService(
      PaymentRepository paymentRepository,
      PaymentStatusHistoryRepository historyRepository,
      PaymentStateMachine stateMachine,
      WalletPort walletPort,
      AuditPort auditPort,
      ApplicationEventPublisher eventPublisher,
      Clock clock) {
    this(
        paymentRepository,
        historyRepository,
        stateMachine,
        walletPort,
        auditPort,
        eventPublisher,
        clock,
        new RetryProperties(
            Duration.ofSeconds(30),
            100,
            3,
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15))));
  }

  /** Applies a {@link BillerOutcome} to a payment in {@code SENT_TO_BILLER} or {@code UNKNOWN}. */
  public PaymentEntity finalizeOutcome(
      PaymentEntity payment,
      String billerCode,
      BillerOutcome outcome,
      UUID actorId,
      UserRole actorRole) {
    PaymentState initialStatus = payment.getCurrentStatus();
    if (initialStatus != PaymentState.SENT_TO_BILLER && initialStatus != PaymentState.UNKNOWN) {
      return payment;
    }

    if (outcome instanceof BillerOutcome.TimedOut) {
      if (initialStatus == PaymentState.SENT_TO_BILLER) {
        transition(payment, PaymentState.UNKNOWN, "Biller status timed out");
      }
      scheduleNextRetry(payment);
      return paymentRepository.save(payment);
    }
    if (outcome instanceof BillerOutcome.Accepted) {
      return payment;
    }

    String reason;
    PaymentState finalState;
    if (outcome instanceof BillerOutcome.Confirmed confirmed) {
      reason =
          confirmed.externalRef() == null ? "Biller confirmed payment" : confirmed.externalRef();
      transition(payment, PaymentState.COMPLETED, reason);
      walletPort.captureHold(
          new CaptureRequest(
              payment.getId(),
              payment.getCustomerId(),
              payment.getBillAmount(),
              payment.getFeeAmount(),
              payment.getAgentId(),
              payment.getAgentCommission()));
      finalState = PaymentState.COMPLETED;
    } else if (outcome instanceof BillerOutcome.Refused refused) {
      reason = refused.message() == null ? refused.reasonCode() : refused.message();
      transition(payment, PaymentState.FAILED, reason);
      transition(payment, PaymentState.REFUNDED, reason);
      walletPort.releaseHold(
          new ReleaseRequest(
              payment.getId(), payment.getCustomerId(), payment.getTotalDebited(), reason));
      finalState = PaymentState.REFUNDED;
    } else {
      return payment;
    }

    payment.setNextRetryAt(null);
    paymentRepository.save(payment);
    auditPort.record(
        new AuditRecord(
            actorId,
            actorRole == null ? "SYSTEM" : actorRole.name(),
            finalState == PaymentState.COMPLETED ? "PAYMENT_COMPLETED" : "PAYMENT_REFUNDED",
            "Payment",
            payment.getId(),
            initialStatus.name(),
            finalState.name(),
            reason,
            clock.instant()));
    eventPublisher.publishEvent(
        new PaymentOutcomeEvent(
            payment.getId(),
            payment.getPaymentReference(),
            payment.getCustomerId(),
            billerCode,
            finalState,
            payment.getTotalDebited(),
            reason,
            clock.instant()));
    return payment;
  }

  private void transition(PaymentEntity payment, PaymentState target, String reason) {
    PaymentState previous = payment.getCurrentStatus();
    stateMachine.transition(previous, target);
    historyRepository.save(
        PaymentStatusHistoryEntity.record(
            payment.getId(), previous, target, reason, clock.instant()));
    payment.setCurrentStatus(target);
  }

  private void scheduleNextRetry(PaymentEntity payment) {
    Duration delay = retryProperties.nextDelayAfter(payment.getRetryCount());
    payment.setNextRetryAt(delay == null ? null : clock.instant().plus(delay));
  }
}
