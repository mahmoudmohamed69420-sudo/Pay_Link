package com.paylink.payment.application;

import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.domain.state.PaymentStateMachine;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.payment.infrastructure.PaymentStatusHistoryRepository;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.port.WalletPort;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Shared Phase-2 payment outcome finalizer reusable by orchestration, callbacks, and retry workers.
 */
@Service
public class PaymentFinalizationService {

  /** Creates a payment finalization service. */
  public PaymentFinalizationService(
      PaymentRepository paymentRepository,
      PaymentStatusHistoryRepository historyRepository,
      PaymentStateMachine stateMachine,
      WalletPort walletPort,
      AuditPort auditPort,
      ApplicationEventPublisher eventPublisher,
      Clock clock) {}

  /** Applies a {@link BillerOutcome} to a payment in {@code SENT_TO_BILLER} or {@code UNKNOWN}. */
  public PaymentEntity finalizeOutcome(
      PaymentEntity payment,
      String billerCode,
      BillerOutcome outcome,
      UUID actorId,
      UserRole actorRole) {
    throw new UnsupportedOperationException("Not implemented yet");
  }
}
