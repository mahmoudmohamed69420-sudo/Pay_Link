package com.paylink.pricing.repository;

import com.paylink.pricing.domain.FeeRuleEntity;
import com.paylink.shared.contract.ServiceCategory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeRuleRepository extends JpaRepository<FeeRuleEntity, UUID> {

    Optional<FeeRuleEntity> findByCategoryAndActiveTrue(ServiceCategory category);
}
