package com.paylink.audit.service;

import com.paylink.audit.domain.AuditLogEntity;
import com.paylink.audit.repository.AuditLogRepository;
import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.port.AuditPort;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService implements AuditPort {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public void record(AuditRecord record) {
        AuditLogEntity entity = new AuditLogEntity(
                record.actorId(),
                record.actorRole() != null ? record.actorRole() : "SYSTEM",
                record.action(),
                record.entityName(),
                record.entityId(),
                record.beforeState(),
                record.afterState(),
                record.reason(),
                record.occurredAt());
        auditLogRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<AuditLogEntity> getTrailForEntity(String entityName, UUID entityId) {
        return auditLogRepository.findByEntityNameAndEntityIdOrderByOccurredAtAsc(entityName, entityId);
    }
}
