package com.paylink.catalog.repository;

import com.paylink.catalog.domain.Biller;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillerRepository extends JpaRepository<Biller, UUID> {
    List<Biller> findByActiveTrue();
    Optional<Biller> findByCode(String code);
    boolean existsByCode(String code);
}
