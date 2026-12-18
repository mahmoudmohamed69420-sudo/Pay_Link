package com.paylink.wallet.repo;

import com.paylink.shared.contract.VerificationLevel;
import com.paylink.wallet.domain.LimitConfig;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Read/write repository for runtime payment tier limits. */
public interface LimitConfigRepository extends JpaRepository<LimitConfig, UUID> {
  Optional<LimitConfig> findByVerificationLevel(VerificationLevel verificationLevel);
}
