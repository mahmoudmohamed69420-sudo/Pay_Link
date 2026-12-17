package com.paylink.payment.application;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.paylink.billerintegration.callback.TopUpNetCallbackEvent;
import com.paylink.payment.domain.BillerCallbackEntity;
import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.domain.PaymentStatusHistoryEntity;
import com.paylink.payment.domain.state.PaymentStateMachine;
import com.paylink.payment.infrastructure.BillerCallbackRepository;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.payment.infrastructure.PaymentStatusHistoryRepository;
import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.PaymentOutcomeEvent;
import com.paylink.shared.contract.PaymentState;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.port.WalletPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TopUpNetCallbackHandlerTest {

  private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");

  private PaymentRepository paymentRepository;
  private PaymentStatusHistoryRepository historyRepository;
  private BillerCallbackRepository callbackRepository;
  private WalletPort walletPort;
  private AuditPort auditPort;
  private List<PaymentOutcomeEvent> publishedEvents;
  private PaymentTopUpNetCallbackHandler handler;

  @BeforeEach
  void setUp() {
    paymentRepository = mock(PaymentRepository.class);
    historyRepository = mock(PaymentStatusHistoryRepository.class);
    callbackRepository = mock(BillerCallbackRepository.class);
    walletPort = mock(WalletPort.class);
    auditPort = mock(AuditPort.class);
    publishedEvents = new ArrayList<>();

    Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
    PaymentFinalizationService finalizationService =
        new PaymentFinalizationService(
            paymentRepository,
            historyRepository,
            new PaymentStateMachine(),
            walletPort,
            auditPort,
            event -> {
              if (event instanceof PaymentOutcomeEvent poe) {
                publishedEvents.add(poe);
              }
            },
            fixedClock);

    handler =
        new PaymentTopUpNetCallbackHandler(
            paymentRepository, callbackRepository, finalizationService, fixedClock);

    when(paymentRepository.save(any(PaymentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    when(historyRepository.save(any(PaymentStatusHistoryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));
    when(callbackRepository.save(any(BillerCallbackEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));
  }

  @Test
  void cb01_successCallbackOnSentToBillerCompletesAndCapturesHold() {
    PaymentEntity payment = paymentInState("PAY-CB-1", PaymentState.SENT_TO_BILLER);
    when(callbackRepository.existsByExternalTxId("TX-9090")).thenReturn(false);
    when(paymentRepository.findByPaymentReference("PAY-CB-1")).thenReturn(Optional.of(payment));

    handler.handle(
        new TopUpNetCallbackEvent(
            "TX-9090",
            "PAY-CB-1",
            new BillerOutcome.Confirmed("TX-9090"),
            "{\"externalTxId\":\"TX-9090\",\"reference\":\"PAY-CB-1\",\"status\":\"success\"}"));

    assertEquals(PaymentState.COMPLETED, payment.getCurrentStatus());
    verify(walletPort, times(1)).captureHold(any());
    verify(walletPort, never()).releaseHold(any());
    verify(auditPort, times(1)).record(any(AuditRecord.class));
    assertEquals(1, publishedEvents.size());
    assertEquals(PaymentState.COMPLETED, publishedEvents.get(0).finalState());

    ArgumentCaptor<BillerCallbackEntity> cbCaptor =
        ArgumentCaptor.forClass(BillerCallbackEntity.class);
    verify(callbackRepository).save(cbCaptor.capture());
    assertEquals("TX-9090", cbCaptor.getValue().getExternalTxId());
    assertTrue(cbCaptor.getValue().isProcessed());
  }

  @Test
  void cb02_failureCallbackOnSentToBillerTransitionsFailedToRefundedAndReleasesHold() {
    PaymentEntity payment = paymentInState("PAY-CB-2", PaymentState.SENT_TO_BILLER);
    when(callbackRepository.existsByExternalTxId("TX-9091")).thenReturn(false);
    when(paymentRepository.findByPaymentReference("PAY-CB-2")).thenReturn(Optional.of(payment));

    handler.handle(
        new TopUpNetCallbackEvent(
            "TX-9091",
            "PAY-CB-2",
            new BillerOutcome.Refused("DECLINED", "Insufficient provider balance"),
            "{\"externalTxId\":\"TX-9091\",\"reference\":\"PAY-CB-2\",\"status\":\"failed\"}"));

    assertEquals(PaymentState.REFUNDED, payment.getCurrentStatus());
    verify(walletPort, times(1)).releaseHold(any());
    verify(walletPort, never()).captureHold(any());
    verify(auditPort, times(1)).record(any(AuditRecord.class));
    assertEquals(1, publishedEvents.size());
    assertEquals(PaymentState.REFUNDED, publishedEvents.get(0).finalState());

    ArgumentCaptor<PaymentStatusHistoryEntity> histCaptor =
        ArgumentCaptor.forClass(PaymentStatusHistoryEntity.class);
    verify(historyRepository, times(2)).save(histCaptor.capture());
    assertEquals(PaymentState.FAILED, histCaptor.getAllValues().get(0).getToStatus());
    assertEquals(PaymentState.REFUNDED, histCaptor.getAllValues().get(1).getToStatus());
  }

  @Test
  void cb03_lateSuccessCallbackOnUnknownClearsRetryAndCompletes() {
    PaymentEntity payment = paymentInState("PAY-CB-3", PaymentState.UNKNOWN);
    payment.setNextRetryAt(NOW.plusSeconds(60));
    when(callbackRepository.existsByExternalTxId("TX-9092")).thenReturn(false);
    when(paymentRepository.findByPaymentReference("PAY-CB-3")).thenReturn(Optional.of(payment));

    handler.handle(
        new TopUpNetCallbackEvent(
            "TX-9092",
            "PAY-CB-3",
            new BillerOutcome.Confirmed("TX-9092"),
            "{\"externalTxId\":\"TX-9092\",\"reference\":\"PAY-CB-3\",\"status\":\"success\"}"));

    assertEquals(PaymentState.COMPLETED, payment.getCurrentStatus());
    assertNull(payment.getNextRetryAt());
    verify(walletPort, times(1)).captureHold(any());
  }

  @Test
  void cb04_duplicateExternalTxIdIgnoredWithZeroSideEffects() {
    when(callbackRepository.existsByExternalTxId("TX-9090")).thenReturn(true);

    handler.handle(
        new TopUpNetCallbackEvent(
            "TX-9090",
            "PAY-CB-1",
            new BillerOutcome.Confirmed("TX-9090"),
            "{\"externalTxId\":\"TX-9090\",\"reference\":\"PAY-CB-1\",\"status\":\"success\"}"));

    verifyNoInteractions(paymentRepository, historyRepository, walletPort, auditPort);
    assertTrue(publishedEvents.isEmpty());
  }

  @Test
  void cb05_newExternalTxIdOnTerminalPaymentIgnoredWithoutDuplicateLedgerOrEvents() {
    PaymentEntity completed = paymentInState("PAY-CB-5", PaymentState.COMPLETED);
    when(callbackRepository.existsByExternalTxId("TX-NEW-999")).thenReturn(false);
    when(paymentRepository.findByPaymentReference("PAY-CB-5")).thenReturn(Optional.of(completed));

    handler.handle(
        new TopUpNetCallbackEvent(
            "TX-NEW-999",
            "PAY-CB-5",
            new BillerOutcome.Confirmed("TX-NEW-999"),
            "{\"externalTxId\":\"TX-NEW-999\",\"reference\":\"PAY-CB-5\",\"status\":\"success\"}"));

    verifyNoInteractions(historyRepository, walletPort, auditPort);
    assertTrue(publishedEvents.isEmpty());
  }

  @Test
  void cb06_unknownPaymentReferenceLogsCleanlyWithoutThrowing() {
    when(callbackRepository.existsByExternalTxId("TX-UNKNOWN")).thenReturn(false);
    when(paymentRepository.findByPaymentReference("PAY-DOES-NOT-EXIST"))
        .thenReturn(Optional.empty());

    assertDoesNotThrow(
        () ->
            handler.handle(
                new TopUpNetCallbackEvent(
                    "TX-UNKNOWN",
                    "PAY-DOES-NOT-EXIST",
                    new BillerOutcome.Confirmed("TX-UNKNOWN"),
                    "{\"externalTxId\":\"TX-UNKNOWN\",\"reference\":\"PAY-DOES-NOT-EXIST\",\"status\":\"success\"}")));

    verifyNoInteractions(historyRepository, walletPort, auditPort);
    assertTrue(publishedEvents.isEmpty());
  }

  private static PaymentEntity paymentInState(String reference, PaymentState state) {
    PaymentEntity entity =
        PaymentEntity.initiate(
            UUID.randomUUID(),
            reference,
            "idem-" + reference,
            UUID.randomUUID(),
            null,
            UUID.randomUUID(),
            UUID.randomUUID(),
            "{}",
            new BigDecimal("50.0000"),
            new BigDecimal("1.0000"),
            BigDecimal.ZERO,
            new BigDecimal("51.0000"),
            "hash",
            NOW);
    entity.setCurrentStatus(state);
    return entity;
  }
}
