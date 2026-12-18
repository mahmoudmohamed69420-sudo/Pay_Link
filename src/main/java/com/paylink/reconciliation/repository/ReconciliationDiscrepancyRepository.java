package com.paylink.reconciliation.repository;

import com.paylink.reconciliation.domain.ReconciliationDiscrepancyEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationDiscrepancyRepository
    extends JpaRepository<ReconciliationDiscrepancyEntity, UUID> {

  List<ReconciliationDiscrepancyEntity> findByResolvedFalseOrderByFlaggedAtDesc();
}
