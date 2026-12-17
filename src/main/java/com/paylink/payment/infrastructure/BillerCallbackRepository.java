package com.paylink.payment.infrastructure;

import com.paylink.payment.domain.BillerCallbackEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for {@link BillerCallbackEntity}. */
public interface BillerCallbackRepository extends JpaRepository<BillerCallbackEntity, UUID> {

  boolean existsByExternalTxId(String externalTxId);
}
