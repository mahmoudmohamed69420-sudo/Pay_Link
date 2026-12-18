package com.paylink.payment.infrastructure;

import com.paylink.payment.domain.PaymentStatusHistoryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link PaymentStatusHistoryEntity}. */
public interface PaymentStatusHistoryRepository
    extends JpaRepository<PaymentStatusHistoryEntity, UUID> {

  List<PaymentStatusHistoryEntity> findByPaymentIdOrderByChangedAtAsc(UUID paymentId);
}
