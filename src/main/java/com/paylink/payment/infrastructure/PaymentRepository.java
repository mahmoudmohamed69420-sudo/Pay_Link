package com.paylink.payment.infrastructure;

import com.paylink.payment.domain.PaymentEntity;
import com.paylink.shared.contract.PaymentState;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Repository for {@link PaymentEntity}. */
public interface PaymentRepository extends JpaRepository<PaymentEntity, UUID> {

  Optional<PaymentEntity> findByPaymentReference(String paymentReference);

  Optional<PaymentEntity> findByIdempotencyKey(String idempotencyKey);

  Page<PaymentEntity> findByCustomerIdOrAgentIdOrderByCreatedAtDesc(
      UUID customerId, UUID agentId, Pageable pageable);

  Page<PaymentEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

  List<PaymentEntity>
      findByCurrentStatusAndRetryCountLessThanAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
          PaymentState currentStatus, int retryCount, Instant nextRetryAt, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select payment from PaymentEntity payment where payment.id = :paymentId")
  Optional<PaymentEntity> findByIdForUpdate(@Param("paymentId") UUID paymentId);
}
