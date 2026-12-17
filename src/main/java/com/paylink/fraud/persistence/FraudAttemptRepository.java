package com.paylink.fraud.persistence;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudAttemptRepository extends JpaRepository<FraudAttempt, UUID> {

    int countByCustomerIdAndAttemptedAtGreaterThan(UUID customerId, Instant after);
}
