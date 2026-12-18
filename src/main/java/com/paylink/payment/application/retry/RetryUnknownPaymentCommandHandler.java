package com.paylink.payment.application.retry;

import com.paylink.billerintegration.factory.BillerAdapterFactory;
import com.paylink.payment.application.PaymentFinalizationService;
import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerStatusQuery;
import com.paylink.shared.contract.PaymentState;
import com.paylink.shared.port.BillerPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Executes a locked claim, external status query, and finalization as separate transactions. */
@Service
public class RetryUnknownPaymentCommandHandler {
  private static final Logger LOGGER =
      LoggerFactory.getLogger(RetryUnknownPaymentCommandHandler.class);

  private final PaymentRepository paymentRepository;
  private final BillerAdapterFactory billerAdapterFactory;
  private final PaymentFinalizationService finalizationService;
  private final TransactionTemplate transactionTemplate;
  private final RetryProperties retryProperties;
  private final Clock clock;

  public RetryUnknownPaymentCommandHandler(
      PaymentRepository paymentRepository,
      BillerAdapterFactory billerAdapterFactory,
      PaymentFinalizationService finalizationService,
      TransactionTemplate transactionTemplate,
      RetryProperties retryProperties,
      Clock clock) {
    this.paymentRepository = paymentRepository;
    this.billerAdapterFactory = billerAdapterFactory;
    this.finalizationService = finalizationService;
    this.transactionTemplate = transactionTemplate;
    this.retryProperties = retryProperties;
    this.clock = clock;
  }

  public void execute(RetryUnknownPaymentCommand command) {
    PaymentEntity claimed = transactionTemplate.execute(status -> claim(command));
    if (claimed == null) {
      return;
    }

    BillerOutcome outcome;
    try {
      BillerPort biller = billerAdapterFactory.getAdapter(command.billerCode());
      if (TransactionSynchronizationManager.isActualTransactionActive()) {
        throw new IllegalStateException("Biller status query cannot run inside a transaction");
      }
      outcome =
          biller.queryStatus(
              new BillerStatusQuery(command.paymentReference(), command.billerCode()));
      if (outcome == null) {
        outcome = new BillerOutcome.TimedOut();
      }
    } catch (RuntimeException exception) {
      LOGGER.warn("Unknown-payment status query failed for {}", command.paymentId(), exception);
      outcome = new BillerOutcome.TimedOut();
    }

    BillerOutcome finalOutcome = outcome;
    transactionTemplate.execute(
        status -> {
          Optional<PaymentEntity> current =
              paymentRepository.findByIdForUpdate(command.paymentId());
          if (current.isEmpty()
              || current.get().getCurrentStatus() != PaymentState.UNKNOWN
              || current.get().getRetryCount() != command.attemptNumber()) {
            return null;
          }
          finalizationService.finalizeOutcome(
              current.get(), command.billerCode(), finalOutcome, null, null);
          return null;
        });
  }

  private PaymentEntity claim(RetryUnknownPaymentCommand command) {
    if (command == null || command.scheduledAt() == null) {
      return null;
    }
    Optional<PaymentEntity> found = paymentRepository.findByIdForUpdate(command.paymentId());
    if (found.isEmpty()) {
      return null;
    }
    PaymentEntity payment = found.get();
    Instant now = clock.instant();
    if (payment.getCurrentStatus() != PaymentState.UNKNOWN
        || payment.getRetryCount() >= retryProperties.maxAttempts()
        || payment.getRetryCount() + 1 != command.attemptNumber()
        || !Objects.equals(payment.getNextRetryAt(), command.scheduledAt())
        || payment.getNextRetryAt() == null
        || payment.getNextRetryAt().isAfter(now)) {
      return null;
    }
    payment.setRetryCount(command.attemptNumber());
    Duration nextDelay = retryProperties.nextDelayAfter(command.attemptNumber());
    payment.setNextRetryAt(nextDelay == null ? null : now.plus(nextDelay));
    return paymentRepository.save(payment);
  }
}
