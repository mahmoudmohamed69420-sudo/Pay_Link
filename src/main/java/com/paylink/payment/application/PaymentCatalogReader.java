package com.paylink.payment.application;

import com.paylink.shared.contract.ServiceCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Interim read-only catalog and inquiry lookup boundary inside {@code com.paylink.payment}.
 *
 * <p>Replaces direct cross-module coupling until a shared {@code CatalogPort} / {@code InquiryPort}
 * is introduced. Implementations must execute read-only queries against {@code bill_inquiries},
 * {@code biller_services}, and {@code billers}.
 */
public interface PaymentCatalogReader {

  Optional<PaymentCatalogView> findServiceAndInquiry(UUID serviceId, UUID inquiryId);

  default String findBillerCodeForService(UUID serviceId) {
    throw new UnsupportedOperationException("Catalog biller lookup is not implemented");
  }

  /** Immutable projection of active biller, service, and bill inquiry metadata. */
  record PaymentCatalogView(
      UUID serviceId,
      UUID inquiryId,
      UUID inquiryUserId,
      String billerCode,
      ServiceCategory category,
      BigDecimal billAmount,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      boolean billerActive,
      boolean serviceActive,
      Instant inquiryExpiresAt) {}
}
