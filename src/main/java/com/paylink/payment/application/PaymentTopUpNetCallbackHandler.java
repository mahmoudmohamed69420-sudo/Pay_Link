package com.paylink.payment.application;

import com.paylink.billerintegration.callback.TopUpNetCallbackEvent;
import com.paylink.billerintegration.callback.TopUpNetCallbackHandler;
import com.paylink.payment.infrastructure.BillerCallbackRepository;
import com.paylink.payment.infrastructure.PaymentRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** Consumes asynchronous TopUpNet callback events and finalizes matching payments idempotently. */
@Service
public class PaymentTopUpNetCallbackHandler implements TopUpNetCallbackHandler {

  /** Creates a TopUpNet callback consumer. */
  public PaymentTopUpNetCallbackHandler(
      PaymentRepository paymentRepository,
      BillerCallbackRepository callbackRepository,
      PaymentFinalizationService finalizationService,
      Clock clock) {}

  @Override
  public void handle(TopUpNetCallbackEvent event) {
    throw new UnsupportedOperationException("Not implemented yet");
  }
}
