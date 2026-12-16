package com.paylink.pricing.repository;

import com.paylink.pricing.domain.PromotionEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PromotionRepository extends JpaRepository<PromotionEntity, UUID> {

    @Query("SELECT p FROM PromotionEntity p WHERE LOWER(p.billerCode) = LOWER(:billerCode) "
            + "AND p.active = true AND :at >= p.startsAt AND :at <= p.endsAt")
    Optional<PromotionEntity> findActivePromotion(
            @Param("billerCode") String billerCode,
            @Param("at") Instant at);
}
