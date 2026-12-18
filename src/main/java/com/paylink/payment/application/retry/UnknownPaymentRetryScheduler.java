package com.paylink.payment.application.retry;

import com.paylink.payment.application.PaymentCatalogReader;
import com.paylink.payment.domain.PaymentEntity;
import com.paylink.payment.infrastructure.PaymentRepository;
import com.paylink.shared.contract.PaymentState;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Dispatches bounded batches of due UNKNOWN-payment retries. */
@Component
@ConditionalOnProperty(
    name = "paylink.retry.scheduling.enabled",
    havingValue = "true",
    matchIfMissing = false)
public class UnknownPaymentRetryScheduler {
  private static final Logger LOGGER = LoggerFactory.getLogger(UnknownPaymentRetryScheduler.class);

  private final PaymentRepository paymentRepository;
  private final PaymentCatalogReader catalogReader;
  private final RetryUnknownPaymentCommandHandler commandHandler;
  private final RetryProperties retryProperties;
  private final Clock clock;

  public UnknownPaymentRetryScheduler(
      PaymentRepository paymentRepository,
      PaymentCatalogReader catalogReader,
      RetryUnknownPaymentCommandHandler commandHandler,
      RetryProperties retryProperties,
      Clock clock) {
    this.paymentRepository = paymentRepository;
    this.catalogReader = catalogReader;
    this.commandHandler = commandHandler;
    this.retryProperties = retryProperties;
    this.clock = clock;
  }

  @Scheduled(fixedDelayString = "${paylink.retry.poll-interval:PT30S}")
  public void dispatchDuePayments() {
    Instant now = clock.instant();
    List<PaymentEntity> due =
        paymentRepository
            .findByCurrentStatusAndRetryCountLessThanAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                PaymentState.UNKNOWN,
                retryProperties.maxAttempts(),
                now,
                PageRequest.of(0, retryProperties.batchSize()));
    for (PaymentEntity payment : due) {
      Instant scheduledAt = payment.getNextRetryAt();
      if (payment.getCurrentStatus() != PaymentState.UNKNOWN
          || payment.getRetryCount() >= retryProperties.maxAttempts()
          || scheduledAt == null
          || scheduledAt.isAfter(now)) {
        continue;
      }
      try {
        String billerCode = catalogReader.findBillerCodeForService(payment.getServiceId());
        commandHandler.execute(
            new RetryUnknownPaymentCommand(
                payment.getId(),
                payment.getPaymentReference(),
                billerCode,
                payment.getRetryCount() + 1,
                scheduledAt));
      } catch (RuntimeException exception) {
        LOGGER.warn("Could not dispatch unknown-payment retry {}", payment.getId(), exception);
      }
    }
  }
}
