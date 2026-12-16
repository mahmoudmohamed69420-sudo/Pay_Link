package com.paylink.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import com.paylink.notification.domain.NotificationLogEntity;
import com.paylink.notification.gateway.NotificationGateway;
import com.paylink.notification.listener.PaymentNotificationListener;
import com.paylink.notification.repository.NotificationLogRepository;
import com.paylink.notification.service.NotificationRetryWorker;
import com.paylink.notification.service.NotificationTemplateService;
import com.paylink.shared.contract.PaymentOutcomeEvent;
import com.paylink.shared.contract.PaymentState;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationResilienceTest {

    @Mock
    private NotificationGateway smsGateway;

    @Mock
    private NotificationGateway pushGateway;

    @Mock
    private NotificationLogRepository logRepository;

    private NotificationRetryWorker retryWorker;
    private PaymentNotificationListener listener;

    @BeforeEach
    void setUp() {
        when(smsGateway.channel()).thenReturn("SMS");
        when(pushGateway.channel()).thenReturn("PUSH");
        when(logRepository.save(any(NotificationLogEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        retryWorker = new NotificationRetryWorker(
                List.of(smsGateway, pushGateway),
                new NotificationTemplateService(),
                logRepository);
        listener = new PaymentNotificationListener(retryWorker);
    }

    // US-20: Sends both SMS and Push notifications on Completed payment
    @Test
    void shouldSendSmsAndPushWhenPaymentCompletes() {
        PaymentOutcomeEvent event = new PaymentOutcomeEvent(
                UUID.randomUUID(),
                "PAY-2026-101",
                UUID.randomUUID(),
                "ELECTRO_CO",
                PaymentState.COMPLETED,
                new BigDecimal("352.50"),
                null,
                Instant.now());

        listener.onPaymentOutcome(event);

        verify(smsGateway, times(1)).send(eq(event.customerId()), contains("PAY-2026-101"));
        verify(pushGateway, times(1)).send(eq(event.customerId()), contains("352.50 EGP succeeded"));

        ArgumentCaptor<NotificationLogEntity> captor = ArgumentCaptor.forClass(NotificationLogEntity.class);
        verify(logRepository, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().stream().allMatch(log -> "SENT".equals(log.getStatus())));
    }

    // Hard Case #5 & US-21: SMS gateway down retries 3 times, marks UNDELIVERED, and never throws
    @Test
    void shouldRetryThreeTimesAndMarkUndeliveredWithoutThrowingWhenSmsDown() {
        doThrow(new RuntimeException("HTTP 500 SMS Gateway Down"))
                .when(smsGateway)
                .send(any(), anyString());

        PaymentOutcomeEvent event = new PaymentOutcomeEvent(
                UUID.randomUUID(),
                "PAY-2026-500",
                UUID.randomUUID(),
                "AQUA_CO",
                PaymentState.COMPLETED,
                new BigDecimal("120.00"),
                null,
                Instant.now());

        assertDoesNotThrow(() -> listener.onPaymentOutcome(event));

        // 1 initial attempt + 3 retries = 4 total calls to SMS gateway
        verify(smsGateway, times(4)).send(any(), anyString());
        // Push still succeeds on attempt 1
        verify(pushGateway, times(1)).send(any(), anyString());

        ArgumentCaptor<NotificationLogEntity> captor = ArgumentCaptor.forClass(NotificationLogEntity.class);
        verify(logRepository, times(2)).save(captor.capture());

        NotificationLogEntity smsLog = captor.getAllValues().stream()
                .filter(l -> "SMS".equals(l.getChannel()))
                .findFirst()
                .orElseThrow();

        assertEquals("UNDELIVERED", smsLog.getStatus());
        assertEquals(4, smsLog.getAttemptCount());
        assertEquals("HTTP 500 SMS Gateway Down", smsLog.getLastError());
    }

    // US-20: Failed/Refunded payment formats failure message with reason
    @Test
    void shouldFormatFailureMessageWhenPaymentFails() {
        PaymentOutcomeEvent event = new PaymentOutcomeEvent(
                UUID.randomUUID(),
                "PAY-2026-999",
                UUID.randomUUID(),
                "TOPUP_NET",
                PaymentState.FAILED,
                new BigDecimal("51.00"),
                "Invalid phone number",
                Instant.now());

        listener.onPaymentOutcome(event);

        verify(smsGateway).send(eq(event.customerId()), contains("failed (Invalid phone number)"));
    }
}
