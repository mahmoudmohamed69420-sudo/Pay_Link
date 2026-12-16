package com.paylink.notification.listener;

import com.paylink.notification.service.NotificationRetryWorker;
import com.paylink.shared.contract.PaymentOutcomeEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PaymentNotificationListener {

    private final NotificationRetryWorker retryWorker;

    public PaymentNotificationListener(NotificationRetryWorker retryWorker) {
        this.retryWorker = retryWorker;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPaymentOutcome(PaymentOutcomeEvent event) {
        retryWorker.dispatchWithRetries(event);
    }
}
