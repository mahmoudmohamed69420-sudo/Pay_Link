package com.paylink.catalog.repository;

import com.paylink.catalog.domain.BillerEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BillerRepository extends JpaRepository<BillerEntity, UUID> {

    List<BillerEntity> findByActiveTrue();

    @Query("SELECT b FROM BillerEntity b JOIN b.services s WHERE s.id = :serviceId")
    Optional<BillerEntity> findByServiceId(@Param("serviceId") UUID serviceId);
}
