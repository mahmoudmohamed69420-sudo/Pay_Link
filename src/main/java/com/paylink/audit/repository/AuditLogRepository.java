package com.paylink.audit.repository;

import com.paylink.audit.domain.AuditLogEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, UUID> {

  List<AuditLogEntity> findByEntityNameAndEntityIdOrderByOccurredAtAsc(
      String entityName, UUID entityId);
}
