package com.paylink.payment.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.billerintegration.factory.BillerAdapterFactory;
import com.paylink.payment.api.CurrentActor;
import com.paylink.payment.api.PayBillRequest;
import com.paylink.payment.api.PaymentResponse;
import com.paylink.payment.application.PaymentCatalogReader.PaymentCatalogView;
import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.domain.PaymentStatusHistoryEntity;
import com.paylink.payment.domain.state.PaymentStateMachine;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.payment.infrastructure.PaymentStatusHistoryRepository;
import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.CaptureRequest;
import com.paylink.shared.contract.FeeQuote;
import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;
import com.paylink.shared.contract.HoldResult;
import com.paylink.shared.contract.PageResponse;
import com.paylink.shared.contract.PaymentOutcomeEvent;
import com.paylink.shared.contract.PaymentState;
import com.paylink.shared.contract.ServiceCategory;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.port.BillerPort;
import com.paylink.shared.port.FraudCheckPort;
import com.paylink.shared.port.PricingPort;
import com.paylink.shared.port.WalletPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

class PaymentOrchestratorTest {

  private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");

  private PaymentRepository paymentRepository;
  private PaymentStatusHistoryRepository historyRepository;
  private PaymentCatalogReader catalogReader;
  private FraudCheckPort fraudCheckPort;
  private PricingPort pricingPort;
  private WalletPort walletPort;
  private AuditPort auditPort;
  private BillerAdapterFactory billerAdapterFactory;
  private BillerPort billerPort;
  private RecordingEventPublisher eventPublisher;
  private PaymentOrchestrator orchestrator;

  private UUID customerId;
  private UUID agentId;
  private UUID serviceId;
  private UUID inquiryId;

  @BeforeEach
  void setUp() {
    paymentRepository = mock(PaymentRepository.class);
    historyRepository = mock(PaymentStatusHistoryRepository.class);
    catalogReader = mock(PaymentCatalogReader.class);
    fraudCheckPort = mock(FraudCheckPort.class);
    pricingPort = mock(PricingPort.class);
    walletPort = mock(WalletPort.class);
    auditPort = mock(AuditPort.class);
    billerAdapterFactory = mock(BillerAdapterFactory.class);
    billerPort = mock(BillerPort.class);
    eventPublisher = new RecordingEventPublisher();

    Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
    PaymentStateMachine stateMachine = new PaymentStateMachine();
    TransactionTemplate txTemplate = new TransactionTemplate(new TrackingTxManager());

    PaymentFinalizationService finalizationService =
        new PaymentFinalizationService(
            paymentRepository,
            historyRepository,
            stateMachine,
            walletPort,
            auditPort,
            eventPublisher,
            fixedClock);

    orchestrator =
        new PaymentOrchestrator(
            paymentRepository,
            historyRepository,
            catalogReader,
            stateMachine,
            fraudCheckPort,
            pricingPort,
            walletPort,
            auditPort,
            billerAdapterFactory,
            finalizationService,
            txTemplate,
            new ObjectMapper(),
            fixedClock);

    customerId = UUID.randomUUID();
    agentId = UUID.randomUUID();
    serviceId = UUID.randomUUID();
    inquiryId = UUID.randomUUID();

    when(paymentRepository.save(any(PaymentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    when(paymentRepository.saveAndFlush(any(PaymentEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));
    when(historyRepository.save(any(PaymentStatusHistoryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));
    when(billerAdapterFactory.getAdapter("ELECTROCO")).thenReturn(billerPort);
    when(billerAdapterFactory.getAdapter("TOPUPNET")).thenReturn(billerPort);
  }

  @Test
  void po01_customerHappyPathHoldsBeforeBillerCallAndFinalizesCompleted() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.success());
    when(billerPort.pay(any())).thenReturn(new BillerOutcome.Confirmed("ELC-1001"));

    PayBillRequest request =
        new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null);
    PaymentResponse response =
        orchestrator.pay(request, "idem-po01", new CurrentActor(customerId, UserRole.CUSTOMER));

    assertEquals(PaymentState.COMPLETED, response.status());
    assertEquals(new BigDecimal("350.00"), response.billAmount());
    assertEquals(new BigDecimal("2.50"), response.serviceFee());
    assertEquals(new BigDecimal("352.50"), response.totalAmount());
    assertNotNull(response.reference());

    InOrder order = inOrder(walletPort, billerPort);
    order.verify(walletPort).holdFunds(any());
    order.verify(billerPort).pay(any());
    order.verify(walletPort).captureHold(any());

    verify(auditPort, times(1)).record(any(AuditRecord.class));
    assertEquals(1, eventPublisher.events.size());
    assertEquals(PaymentState.COMPLETED, eventPublisher.events.get(0).finalState());

    ArgumentCaptor<PaymentStatusHistoryEntity> histCaptor =
        ArgumentCaptor.forClass(PaymentStatusHistoryEntity.class);
    verify(historyRepository, times(4)).save(histCaptor.capture());
    List<PaymentStatusHistoryEntity> entries = histCaptor.getAllValues();
    assertNull(entries.get(0).getFromStatus());
    assertEquals(PaymentState.INITIATED, entries.get(0).getToStatus());
    assertEquals(PaymentState.INITIATED, entries.get(1).getFromStatus());
    assertEquals(PaymentState.FUNDS_HELD, entries.get(1).getToStatus());
    assertEquals(PaymentState.FUNDS_HELD, entries.get(2).getFromStatus());
    assertEquals(PaymentState.SENT_TO_BILLER, entries.get(2).getToStatus());
    assertEquals(PaymentState.SENT_TO_BILLER, entries.get(3).getFromStatus());
    assertEquals(PaymentState.COMPLETED, entries.get(3).getToStatus());
  }

  @Test
  void po02_agentPaymentComputes40PercentCommissionAcrossStandardMobileAndPromo() {
    // Case 1: 350.00 ElectroCo bill with 2.50 fee -> 1.0000 commission
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", agentId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(pricingPort.calculateAgentCommission(new BigDecimal("2.5000")))
        .thenReturn(new BigDecimal("1.0000"));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.success());
    when(billerPort.pay(any())).thenReturn(new BillerOutcome.Confirmed("ELC-AGT-1"));

    PayBillRequest request =
        new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), customerId);
    orchestrator.pay(request, "idem-agt-1", new CurrentActor(agentId, UserRole.AGENT));

    verify(walletPort)
        .captureHold(
            argThat(
                (CaptureRequest cap) ->
                    agentId.equals(cap.agentWalletOwnerId())
                        && new BigDecimal("1.0000").compareTo(cap.agentCommission()) == 0));

    // Case 2: 50.00 mobile top-up with 1.00 min fee -> 0.4000 commission
    UUID mobileSvc = UUID.randomUUID();
    UUID mobileInq = UUID.randomUUID();
    when(catalogReader.findServiceAndInquiry(mobileSvc, mobileInq))
        .thenReturn(
            Optional.of(
                new PaymentCatalogView(
                    mobileSvc,
                    mobileInq,
                    agentId,
                    "TOPUPNET",
                    ServiceCategory.MOBILE_TOPUP,
                    new BigDecimal("50.0000"),
                    new BigDecimal("5.0000"),
                    new BigDecimal("10000.0000"),
                    true,
                    true,
                    NOW.plusSeconds(300))));
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("50.0000"),
                new BigDecimal("1.0000"),
                new BigDecimal("51.0000"),
                false));
    when(pricingPort.calculateAgentCommission(new BigDecimal("1.0000")))
        .thenReturn(new BigDecimal("0.4000"));
    when(billerPort.pay(any())).thenReturn(new BillerOutcome.Confirmed("TOP-AGT-2"));

    orchestrator.pay(
        new PayBillRequest(mobileSvc, mobileInq, Map.of("phoneNumber", "01012345678"), customerId),
        "idem-agt-2",
        new CurrentActor(agentId, UserRole.AGENT));

    verify(walletPort)
        .captureHold(
            argThat(
                (CaptureRequest cap) ->
                    agentId.equals(cap.agentWalletOwnerId())
                        && new BigDecimal("0.4000").compareTo(cap.agentCommission()) == 0));

    // Case 3: Active promotion -> 0.0000 fee -> 0.0000 commission
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("50.0000"),
                new BigDecimal("0.0000"),
                new BigDecimal("50.0000"),
                true));
    when(pricingPort.calculateAgentCommission(new BigDecimal("0.0000")))
        .thenReturn(new BigDecimal("0.0000"));

    orchestrator.pay(
        new PayBillRequest(mobileSvc, mobileInq, Map.of("phoneNumber", "01012345678"), customerId),
        "idem-agt-3",
        new CurrentActor(agentId, UserRole.AGENT));

    verify(walletPort)
        .captureHold(
            argThat(
                (CaptureRequest cap) ->
                    agentId.equals(cap.agentWalletOwnerId())
                        && new BigDecimal("0.0000").compareTo(cap.agentCommission()) == 0));
  }

  @Test
  void po03_fraudRejectionTransitionsInitiatedToRejectedWithoutHoldingOrCallingBiller() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any()))
        .thenReturn(
            FraudDecision.reject(
                FraudRejectionReason.DAILY_LIMIT_EXCEEDED, "Daily tier limit exceeded"));

    PaymentResponse response =
        orchestrator.pay(
            new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null),
            "idem-po03",
            new CurrentActor(customerId, UserRole.CUSTOMER));

    assertEquals(PaymentState.REJECTED, response.status());
    verifyNoInteractions(walletPort, billerPort);
    verify(auditPort).record(any(AuditRecord.class));

    ArgumentCaptor<PaymentStatusHistoryEntity> captor =
        ArgumentCaptor.forClass(PaymentStatusHistoryEntity.class);
    verify(historyRepository, times(2)).save(captor.capture());
    assertEquals(PaymentState.INITIATED, captor.getAllValues().get(0).getToStatus());
    assertEquals(PaymentState.REJECTED, captor.getAllValues().get(1).getToStatus());
  }

  @Test
  void po04_insufficientFundsTransitionsInitiatedToRejectedWithoutBillerCall() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.insufficientFunds());

    PaymentResponse response =
        orchestrator.pay(
            new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null),
            "idem-po04",
            new CurrentActor(customerId, UserRole.CUSTOMER));

    assertEquals(PaymentState.REJECTED, response.status());
    verify(walletPort, never()).captureHold(any());
    verify(walletPort, never()).releaseHold(any());
    verifyNoInteractions(billerPort);
  }

  @Test
  void po05_idempotencyReturnsCachedResponseOnSamePayloadAndThrows409OnDifferentPayload() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.success());
    when(billerPort.pay(any())).thenReturn(new BillerOutcome.Confirmed("ELC-IDEM-1"));

    AtomicReference<PaymentEntity> stored = new AtomicReference<>();
    when(paymentRepository.saveAndFlush(any(PaymentEntity.class)))
        .thenAnswer(
            inv -> {
              PaymentEntity entity = inv.getArgument(0);
              stored.set(entity);
              return entity;
            });

    PayBillRequest sameRequest =
        new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null);
    PaymentResponse first =
        orchestrator.pay(sameRequest, "abc-123", new CurrentActor(customerId, UserRole.CUSTOMER));

    when(paymentRepository.findByIdempotencyKey("abc-123"))
        .thenAnswer(inv -> Optional.of(stored.get()));

    PaymentResponse duplicate =
        orchestrator.pay(sameRequest, "abc-123", new CurrentActor(customerId, UserRole.CUSTOMER));

    assertEquals(first.reference(), duplicate.reference());
    assertEquals(first.status(), duplicate.status());
    verify(walletPort, times(1)).holdFunds(any());
    verify(billerPort, times(1)).pay(any());

    PayBillRequest conflictingRequest =
        new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-999"), null);
    assertThrows(
        IdempotencyConflictException.class,
        () ->
            orchestrator.pay(
                conflictingRequest, "abc-123", new CurrentActor(customerId, UserRole.CUSTOMER)));
  }

  @Test
  void po06_concurrentInsertRaceRecoversSafelyOnDataIntegrityViolation() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());

    AtomicReference<PaymentEntity> attempted = new AtomicReference<>();
    when(paymentRepository.saveAndFlush(any(PaymentEntity.class)))
        .thenAnswer(
            inv -> {
              attempted.set(inv.getArgument(0));
              throw new DataIntegrityViolationException("duplicate idempotency_key");
            });

    PayBillRequest request =
        new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null);
    when(paymentRepository.findByIdempotencyKey("race-key"))
        .thenReturn(Optional.empty())
        .thenAnswer(inv -> Optional.of(attempted.get()));

    PaymentResponse recovered =
        orchestrator.pay(request, "race-key", new CurrentActor(customerId, UserRole.CUSTOMER));
    assertEquals(attempted.get().getPaymentReference(), recovered.reference());
    verify(walletPort, never()).holdFunds(any());

    // Conflicting hash in concurrent winner -> 409
    PaymentEntity differentWinner =
        PaymentEntity.initiate(
            UUID.randomUUID(),
            "PAY-OTHER",
            "race-key-2",
            customerId,
            null,
            serviceId,
            inquiryId,
            "{}",
            new BigDecimal("350.0000"),
            new BigDecimal("2.5000"),
            BigDecimal.ZERO,
            new BigDecimal("352.5000"),
            "different-hash",
            NOW);
    when(paymentRepository.findByIdempotencyKey("race-key-2"))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(differentWinner));

    assertThrows(
        IdempotencyConflictException.class,
        () ->
            orchestrator.pay(
                request, "race-key-2", new CurrentActor(customerId, UserRole.CUSTOMER)));
  }

  @Test
  void po07_billerRefusalTransitionsSentToBillerToFailedToRefundedAndReleasesHold() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.success());
    when(billerPort.pay(any())).thenReturn(new BillerOutcome.Refused("OVERPAYMENT", "Rejected"));

    PaymentResponse response =
        orchestrator.pay(
            new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null),
            "idem-po07",
            new CurrentActor(customerId, UserRole.CUSTOMER));

    assertEquals(PaymentState.REFUNDED, response.status());
    verify(walletPort, times(1)).releaseHold(any());
    verify(walletPort, never()).captureHold(any());
    verify(auditPort, times(1)).record(any(AuditRecord.class));
    assertEquals(1, eventPublisher.events.size());
    assertEquals(PaymentState.REFUNDED, eventPublisher.events.get(0).finalState());

    ArgumentCaptor<PaymentStatusHistoryEntity> captor =
        ArgumentCaptor.forClass(PaymentStatusHistoryEntity.class);
    verify(historyRepository, times(5)).save(captor.capture());
    List<PaymentStatusHistoryEntity> hist = captor.getAllValues();
    assertEquals(PaymentState.FAILED, hist.get(3).getToStatus());
    assertEquals(PaymentState.FAILED, hist.get(4).getFromStatus());
    assertEquals(PaymentState.REFUNDED, hist.get(4).getToStatus());
  }

  @Test
  void po08_billerTimeoutTransitionsToUnknownAndSchedulesRetryWithoutReleaseOrCapture() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.success());
    when(billerPort.pay(any())).thenReturn(new BillerOutcome.TimedOut());

    AtomicReference<PaymentEntity> lastSaved = new AtomicReference<>();
    when(paymentRepository.save(any(PaymentEntity.class)))
        .thenAnswer(
            inv -> {
              PaymentEntity entity = inv.getArgument(0);
              lastSaved.set(entity);
              return entity;
            });

    PaymentResponse response =
        orchestrator.pay(
            new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null),
            "idem-po08",
            new CurrentActor(customerId, UserRole.CUSTOMER));

    assertEquals(PaymentState.UNKNOWN, response.status());
    assertEquals(0, lastSaved.get().getRetryCount());
    assertEquals(NOW.plusSeconds(60), lastSaved.get().getNextRetryAt());
    verify(walletPort, never()).releaseHold(any());
    verify(walletPort, never()).captureHold(any());
  }

  @Test
  void po09_asyncAcceptedKeepsSentToBillerAndHoldsFunds() {
    stubActiveCatalog("TOPUPNET", ServiceCategory.MOBILE_TOPUP, "50.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("50.0000"),
                new BigDecimal("1.0000"),
                new BigDecimal("51.0000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.success());
    when(billerPort.pay(any())).thenReturn(new BillerOutcome.Accepted("TOP-123"));

    PaymentResponse response =
        orchestrator.pay(
            new PayBillRequest(serviceId, inquiryId, Map.of("phoneNumber", "01012345678"), null),
            "idem-po09",
            new CurrentActor(customerId, UserRole.CUSTOMER));

    assertEquals(PaymentState.SENT_TO_BILLER, response.status());
    verify(walletPort, times(1)).holdFunds(any());
    verify(walletPort, never()).captureHold(any());
    verify(walletPort, never()).releaseHold(any());
  }

  @Test
  void po10_noDatabaseTransactionIsActiveDuringBillerHttpCall() {
    stubActiveCatalog("ELECTROCO", ServiceCategory.ELECTRICITY, "350.0000", customerId);
    when(pricingPort.calculateFee(any()))
        .thenReturn(
            new FeeQuote(
                new BigDecimal("350.0000"),
                new BigDecimal("2.5000"),
                new BigDecimal("352.5000"),
                false));
    when(fraudCheckPort.check(any())).thenReturn(FraudDecision.allow());
    when(walletPort.holdFunds(any())).thenReturn(HoldResult.success());

    AtomicBoolean txActiveDuringBillerCall = new AtomicBoolean(true);
    when(billerPort.pay(any()))
        .thenAnswer(
            inv -> {
              txActiveDuringBillerCall.set(
                  TransactionSynchronizationManager.isActualTransactionActive());
              return new BillerOutcome.Confirmed("ELC-TX-CHECK");
            });

    orchestrator.pay(
        new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null),
        "idem-po10",
        new CurrentActor(customerId, UserRole.CUSTOMER));

    assertFalse(txActiveDuringBillerCall.get());
  }

  @Test
  void po11_getByReferenceAndListPaymentsRespectScopingAnd404() {
    PaymentEntity owned =
        PaymentEntity.initiate(
            UUID.randomUUID(),
            "PAY-OWN-1",
            "idem-own-1",
            customerId,
            null,
            serviceId,
            inquiryId,
            "{}",
            new BigDecimal("350.0000"),
            new BigDecimal("2.5000"),
            BigDecimal.ZERO,
            new BigDecimal("352.5000"),
            "hash",
            NOW);
    owned.setCurrentStatus(PaymentState.COMPLETED);

    when(paymentRepository.findByPaymentReference("PAY-OWN-1")).thenReturn(Optional.of(owned));
    when(paymentRepository.findByPaymentReference("PAY-MISSING")).thenReturn(Optional.empty());
    when(paymentRepository.findByCustomerIdOrAgentIdOrderByCreatedAtDesc(
            customerId, customerId, PageRequest.of(0, 20)))
        .thenReturn(new PageImpl<>(List.of(owned), PageRequest.of(0, 20), 1));

    PaymentResponse found =
        orchestrator.getByReference("PAY-OWN-1", new CurrentActor(customerId, UserRole.CUSTOMER));
    assertEquals("PAY-OWN-1", found.reference());
    assertEquals(new BigDecimal("350.00"), found.billAmount());

    assertThrows(
        PaymentNotFoundException.class,
        () ->
            orchestrator.getByReference(
                "PAY-MISSING", new CurrentActor(customerId, UserRole.CUSTOMER)));

    PageResponse<PaymentResponse> page =
        orchestrator.listPayments(0, 20, new CurrentActor(customerId, UserRole.CUSTOMER));
    assertEquals(1, page.totalItems());
    assertEquals(1, page.items().size());
  }

  @Test
  void po12_inactiveBillerOrServiceRejectedWithoutHoldingFunds() {
    when(catalogReader.findServiceAndInquiry(serviceId, inquiryId))
        .thenReturn(
            Optional.of(
                new PaymentCatalogView(
                    serviceId,
                    inquiryId,
                    customerId,
                    "AQUACO",
                    ServiceCategory.WATER,
                    new BigDecimal("250.0000"),
                    new BigDecimal("5.0000"),
                    new BigDecimal("10000.0000"),
                    false,
                    true,
                    NOW.plusSeconds(300))));

    assertThrows(
        PaymentValidationException.class,
        () ->
            orchestrator.pay(
                new PayBillRequest(serviceId, inquiryId, Map.of("accountNumber", "WTR-1"), null),
                "idem-po12",
                new CurrentActor(customerId, UserRole.CUSTOMER)));
    verifyNoInteractions(walletPort, billerPort);
  }

  @Test
  void po13_expiredInquiryRejectedWithoutHoldingFunds() {
    when(catalogReader.findServiceAndInquiry(serviceId, inquiryId))
        .thenReturn(
            Optional.of(
                new PaymentCatalogView(
                    serviceId,
                    inquiryId,
                    customerId,
                    "ELECTROCO",
                    ServiceCategory.ELECTRICITY,
                    new BigDecimal("350.0000"),
                    new BigDecimal("5.0000"),
                    new BigDecimal("10000.0000"),
                    true,
                    true,
                    NOW.minusSeconds(1))));

    assertThrows(
        PaymentValidationException.class,
        () ->
            orchestrator.pay(
                new PayBillRequest(serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), null),
                "idem-po13",
                new CurrentActor(customerId, UserRole.CUSTOMER)));
    verifyNoInteractions(walletPort, billerPort);
  }

  @Test
  void po14_nonAgentAttemptingOnBehalfOfCustomerThrowsForbidden403() {
    assertThrows(
        ForbiddenActorException.class,
        () ->
            orchestrator.pay(
                new PayBillRequest(
                    serviceId, inquiryId, Map.of("meterNumber", "MTR-100"), UUID.randomUUID()),
                "idem-po14",
                new CurrentActor(customerId, UserRole.CUSTOMER)));
    verifyNoInteractions(catalogReader, walletPort, billerPort);
  }

  private void stubActiveCatalog(
      String billerCode, ServiceCategory category, String amount, UUID ownerId) {
    when(catalogReader.findServiceAndInquiry(serviceId, inquiryId))
        .thenReturn(
            Optional.of(
                new PaymentCatalogView(
                    serviceId,
                    inquiryId,
                    ownerId,
                    billerCode,
                    category,
                    new BigDecimal(amount),
                    new BigDecimal("5.0000"),
                    new BigDecimal("10000.0000"),
                    true,
                    true,
                    NOW.plusSeconds(300))));
  }

  private static final class RecordingEventPublisher
      implements org.springframework.context.ApplicationEventPublisher {
    private final java.util.List<PaymentOutcomeEvent> events = new java.util.ArrayList<>();

    @Override
    public void publishEvent(Object event) {
      if (event instanceof PaymentOutcomeEvent outcomeEvent) {
        events.add(outcomeEvent);
      }
    }
  }

  private static final class TrackingTxManager implements PlatformTransactionManager {
    @Override
    public TransactionStatus getTransaction(TransactionDefinition definition) {
      TransactionSynchronizationManager.setActualTransactionActive(true);
      return new SimpleTransactionStatus();
    }

    @Override
    public void commit(TransactionStatus status) {
      TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Override
    public void rollback(TransactionStatus status) {
      TransactionSynchronizationManager.setActualTransactionActive(false);
    }
  }
}
