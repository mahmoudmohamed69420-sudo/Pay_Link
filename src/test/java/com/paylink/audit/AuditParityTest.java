package com.paylink.audit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.paylink.audit.domain.AuditLogEntity;
import com.paylink.audit.repository.AuditLogRepository;
import com.paylink.audit.service.AuditService;
import com.paylink.shared.contract.AuditRecord;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuditParityTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditService auditService;

    @Test
    void shouldPersistImmutableAuditRecordWithAllFields() {
        UUID actorId = UUID.randomUUID();
        UUID entityId = UUID.randomUUID();
        Instant now = Instant.now();

        AuditRecord record = new AuditRecord(
                actorId,
                "SUPPORT",
                "MANUAL_REFUND",
                "Payment",
                entityId,
                "{\"state\":\"UNKNOWN\"}",
                "{\"state\":\"REFUNDED\"}",
                "Biller confirmed failure after timeout",
                now);

        auditService.record(record);

        ArgumentCaptor<AuditLogEntity> captor = ArgumentCaptor.forClass(AuditLogEntity.class);
        verify(auditLogRepository, times(1)).save(captor.capture());

        AuditLogEntity saved = captor.getValue();
        assertEquals(actorId, saved.getActorId());
        assertEquals("SUPPORT", saved.getActorRole());
        assertEquals("MANUAL_REFUND", saved.getAction());
        assertEquals("Payment", saved.getEntityName());
        assertEquals(entityId, saved.getEntityId());
        assertEquals("{\"state\":\"UNKNOWN\"}", saved.getBeforeState());
        assertEquals("{\"state\":\"REFUNDED\"}", saved.getAfterState());
        assertEquals("Biller confirmed failure after timeout", saved.getReason());
        assertEquals(now, saved.getOccurredAt());
    }
}
