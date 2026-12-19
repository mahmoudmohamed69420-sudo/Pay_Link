package com.paylink.payment.infrastructure;

import com.paylink.payment.application.PaymentCatalogReader;
import com.paylink.shared.contract.ServiceCategory;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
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
    String sql =
        """
        SELECT s.id AS service_id,
               i.inquiry_id AS inquiry_id,
               i.user_id AS inquiry_user_id,
               b.code AS biller_code,
               s.category AS category,
               i.bill_amount AS bill_amount,
               s.min_amount AS min_amount,
               s.max_amount AS max_amount,
               b.active AS biller_active,
               s.active AS service_active,
               i.expires_at AS inquiry_expires_at
        FROM bill_inquiries i
        JOIN biller_services s ON s.id = i.service_id
        JOIN billers b ON b.id = s.biller_id
        WHERE s.id = ? AND i.inquiry_id = ?
        """;
    List<PaymentCatalogView> rows =
        jdbcTemplate.query(
            sql,
            (rs, rowNum) -> {
              Timestamp expires = rs.getTimestamp("inquiry_expires_at");
              Instant expiresAt = expires != null ? expires.toInstant() : null;
              String userIdRaw = rs.getString("inquiry_user_id");
              return new PaymentCatalogView(
                  UUID.fromString(rs.getString("service_id")),
                  UUID.fromString(rs.getString("inquiry_id")),
                  userIdRaw != null ? UUID.fromString(userIdRaw) : null,
                  rs.getString("biller_code"),
                  ServiceCategory.valueOf(rs.getString("category")),
                  rs.getBigDecimal("bill_amount"),
                  rs.getBigDecimal("min_amount"),
                  rs.getBigDecimal("max_amount"),
                  rs.getBoolean("biller_active"),
                  rs.getBoolean("service_active"),
                  expiresAt);
            },
            serviceId,
            inquiryId);
    return rows.stream().findFirst();
  }

  @Override
  public String findBillerCodeForService(UUID serviceId) {
    String sql =
        """
        SELECT b.code
        FROM biller_services s
        JOIN billers b ON b.id = s.biller_id
        WHERE s.id = ?
        """;
    return jdbcTemplate.queryForObject(sql, String.class, serviceId);
  }
}
