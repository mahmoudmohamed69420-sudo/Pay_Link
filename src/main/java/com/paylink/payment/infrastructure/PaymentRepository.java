package com.paylink.payment.infrastructure;

import com.paylink.payment.domain.PaymentEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link PaymentEntity}. */
public interface PaymentRepository extends JpaRepository<PaymentEntity, UUID> {

  Optional<PaymentEntity> findByPaymentReference(String paymentReference);

  Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);

  Page<PaymentEntity> findByCustomerIdOrAgentIdOrderByCreatedAtDesc(
      UUID customerId, UUID agentId, Pageable pageable);

  Page<PaymentEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
