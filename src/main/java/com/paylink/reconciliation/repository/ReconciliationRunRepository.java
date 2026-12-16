package com.paylink.reconciliation.repository;

import com.paylink.reconciliation.domain.ReconciliationRunEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationRunRepository extends JpaRepository<ReconciliationRunEntity, UUID> {
}
