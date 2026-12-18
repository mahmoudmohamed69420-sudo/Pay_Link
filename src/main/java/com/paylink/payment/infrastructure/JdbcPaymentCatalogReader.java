package com.paylink.payment.infrastructure;

import com.paylink.payment.application.PaymentCatalogReader;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read-only JDBC implementation of {@link PaymentCatalogReader} querying {@code bill_inquiries},
 * {@code biller_services}, and {@code billers}.
 */
@Repository
public class JdbcPaymentCatalogReader implements PaymentCatalogReader {

  private final JdbcTemplate jdbcTemplate;

  /** Creates a read-only catalog reader backed by {@link JdbcTemplate}. */
  public JdbcPaymentCatalogReader(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Optional<PaymentCatalogView> findServiceAndInquiry(UUID serviceId, UUID inquiryId) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  @Override
  public String findBillerCodeForService(UUID serviceId) {
    return jdbcTemplate.queryForObject(
        "SELECT b.code FROM biller_services s JOIN billers b ON b.biller_id = s.biller_id WHERE s.service_id = ?",
        String.class,
        serviceId);
  }
}
