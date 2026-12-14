package com.paylink.catalog.repository;

import com.paylink.catalog.domain.BillerServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillerServiceRepository extends JpaRepository<BillerServiceEntity, UUID> {
    List<BillerServiceEntity> findByBillerIdAndActiveTrue(UUID billerId);
    Optional<BillerServiceEntity> findByServiceCode(String serviceCode);
}
