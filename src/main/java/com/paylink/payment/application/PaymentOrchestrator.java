package com.paylink.payment.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.billerintegration.factory.BillerAdapterFactory;
import com.paylink.payment.api.CurrentActor;
import com.paylink.payment.api.PayBillRequest;
import com.paylink.payment.api.PaymentResponse;
import com.paylink.payment.domain.state.PaymentStateMachine;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.payment.infrastructure.PaymentStatusHistoryRepository;
import com.paylink.shared.contract.PageResponse;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.port.FraudCheckPort;
import com.paylink.shared.port.PricingPort;
import com.paylink.shared.port.WalletPort;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Orchestrates utility bill payments using split transactions around biller HTTP calls. */
@Service
public class PaymentOrchestrator {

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
      Clock clock) {}

  /** Executes an idempotent bill payment request. */
  public PaymentResponse pay(PayBillRequest request, String idempotencyKey, CurrentActor actor) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  /** Looks up a single payment by reference, scoped to owner or SUPPORT/ADMIN. */
  public PaymentResponse getByReference(String reference, CurrentActor actor) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  /** Lists paginated payments scoped to caller (or all for SUPPORT/ADMIN). */
  public PageResponse<PaymentResponse> listPayments(int page, int size, CurrentActor actor) {
    throw new UnsupportedOperationException("Not implemented yet");
  }
}
