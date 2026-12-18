package com.paylink.wallet.service;

import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.VerificationLevel;
import com.paylink.shared.error.BadRequestException;
import com.paylink.shared.error.NotFoundException;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.util.AuditJson;
import com.paylink.shared.web.CurrentUser;
import com.paylink.wallet.domain.LimitConfig;
import com.paylink.wallet.repo.LimitConfigRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin read/write access to verification tier payment limits. */
@Service
public class LimitService {

  /** Public representation of a tier's active payment limits. */
  public record LimitResponse(
      VerificationLevel verificationLevel,
      BigDecimal singlePaymentLimit,
      BigDecimal dailyPaymentLimit,
      Instant updatedAt) {

    static LimitResponse from(LimitConfig config) {
      return new LimitResponse(
          config.getVerificationLevel(),
          config.getSinglePaymentLimit().setScale(2, RoundingMode.HALF_UP),
          config.getDailyPaymentLimit().setScale(2, RoundingMode.HALF_UP),
          config.getUpdatedAt());
    }
  }

  /** Request payload for updating a verification tier's limits. */
  public record UpdateLimitRequest(
      BigDecimal singlePaymentLimit, BigDecimal dailyPaymentLimit, String reason) {}

  private final LimitConfigRepository limits;
  private final AuditPort audit;
  private final Clock clock;

  /** Creates the limit service. */
  public LimitService(LimitConfigRepository limits, AuditPort audit, Clock clock) {
    this.limits = limits;
    this.audit = audit;
    this.clock = clock;
  }

  /** Returns all configured tier limits sorted by verification level. */
  @Transactional(readOnly = true)
  public List<LimitResponse> list() {
    return limits.findAll(Sort.by("verificationLevel")).stream().map(LimitResponse::from).toList();
  }

  /** Updates one tier's limits and records a {@code LIMIT_UPDATED} audit entry. */
  @Transactional
  public LimitResponse update(
      CurrentUser admin, VerificationLevel level, UpdateLimitRequest request) {
    if (request == null || request.reason() == null || request.reason().isBlank()) {
      throw new BadRequestException("REASON_REQUIRED", "A documented reason is required");
    }
    if (request.singlePaymentLimit() == null || request.dailyPaymentLimit() == null) {
      throw new BadRequestException(
          "LIMIT_REQUIRED", "Both single and daily payment limits are required");
    }
    LimitConfig config =
        limits
            .findByVerificationLevel(level)
            .orElseThrow(
                () -> new NotFoundException("LIMIT_NOT_FOUND", "No limit config for " + level));

    String before = state(config);
    Instant now = clock.instant();
    config.update(request.singlePaymentLimit(), request.dailyPaymentLimit(), now);
    audit.record(
        new AuditRecord(
            admin.id(),
            admin.role().name(),
            "LIMIT_UPDATED",
            "LimitConfig",
            config.getId(),
            before,
            state(config),
            request.reason(),
            now));
    return LimitResponse.from(config);
  }

  private static String state(LimitConfig config) {
    return AuditJson.of(
        "singlePaymentLimit", config.getSinglePaymentLimit().toPlainString(),
        "dailyPaymentLimit", config.getDailyPaymentLimit().toPlainString());
  }
}
