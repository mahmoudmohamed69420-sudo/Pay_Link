package com.paylink.payment.application;

import com.paylink.billerintegration.callback.TopUpNetCallbackEvent;
import com.paylink.billerintegration.callback.TopUpNetCallbackHandler;
import com.paylink.payment.domain.BillerCallbackEntity;
import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.infrastructure.BillerCallbackRepository;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.shared.contract.PaymentState;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** Consumes asynchronous TopUpNet callback events and finalizes matching payments idempotently. */
@Service
public class PaymentTopUpNetCallbackHandler implements TopUpNetCallbackHandler {

  /** Creates a TopUpNet callback consumer. */
  private final PaymentRepository paymentRepository;

  private final BillerCallbackRepository callbackRepository;
  private final PaymentFinalizationService finalizationService;
  private final Clock clock;

  public PaymentTopUpNetCallbackHandler(
      PaymentRepository paymentRepository,
      BillerCallbackRepository callbackRepository,
      PaymentFinalizationService finalizationService,
      Clock clock) {
    this.paymentRepository = paymentRepository;
    this.callbackRepository = callbackRepository;
    this.finalizationService = finalizationService;
    this.clock = clock;
  }

  @Override
  public void handle(TopUpNetCallbackEvent event) {
    if (callbackRepository.existsByExternalTxId(event.externalTxId())) {
      return;
    }
    java.util.Optional<PaymentEntity> payment =
        paymentRepository.findByPaymentReference(event.paymentReference());
    if (payment.isEmpty()) {
      return;
    }
    if (payment.get().getCurrentStatus() == PaymentState.COMPLETED
        || payment.get().getCurrentStatus() == PaymentState.REFUNDED) {
      return;
    }
    finalizationService.finalizeOutcome(payment.get(), "TOPUPNET", event.outcome(), null, null);
    callbackRepository.save(
        BillerCallbackEntity.of(
            payment.get().getId(),
            event.externalTxId(),
            event.rawPayload(),
            true,
            clock.instant()));
  }
}
