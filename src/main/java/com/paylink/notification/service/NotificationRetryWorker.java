package com.paylink.notification.service;

import com.paylink.notification.domain.NotificationLogEntity;
import com.paylink.notification.gateway.NotificationGateway;
import com.paylink.notification.repository.NotificationLogRepository;
import com.paylink.shared.contract.PaymentOutcomeEvent;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class NotificationRetryWorker {

    private static final int MAX_RETRIES = 3;

    private final List<NotificationGateway> gateways;
    private final NotificationTemplateService templateService;
    private final NotificationLogRepository logRepository;

    public NotificationRetryWorker(
            List<NotificationGateway> gateways,
            NotificationTemplateService templateService,
            NotificationLogRepository logRepository) {
        this.gateways = gateways;
        this.templateService = templateService;
        this.logRepository = logRepository;
    }

    public void dispatchWithRetries(PaymentOutcomeEvent event) {
        String message = templateService.buildMessage(event);

        for (NotificationGateway gateway : gateways) {
            NotificationLogEntity log = new NotificationLogEntity();
            log.setPaymentId(event.paymentId());
            log.setPaymentReference(event.paymentReference());
            log.setCustomerId(event.customerId());
            log.setChannel(gateway.channel());
            log.setMessage(message);
            log.setStatus("PENDING");

            boolean delivered = false;
            int maxAttempts = 1 + MAX_RETRIES; // Initial attempt + 3 retries

            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                log.setAttemptCount(attempt);
                try {
                    gateway.send(event.customerId(), message);
                    log.setStatus("SENT");
                    log.setLastError(null);
                    delivered = true;
                    break;
                } catch (Exception ex) {
                    log.setLastError(ex.getMessage());
                }
            }

            if (!delivered) {
                log.setStatus("UNDELIVERED");
            }

            logRepository.save(log);
        }
    }
}
