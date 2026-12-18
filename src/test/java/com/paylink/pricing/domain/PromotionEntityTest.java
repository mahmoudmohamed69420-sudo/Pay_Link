package com.paylink.pricing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PromotionEntityTest {

  @Test
  void storesAndReturnsPromotionWindowAndStatus() {
    PromotionEntity promotion = new PromotionEntity();
    Instant start = Instant.parse("2026-12-01T00:00:00Z");
    Instant end = Instant.parse("2026-12-31T23:59:59Z");

    assertThat(promotion.getId()).isNull();
    assertThat(promotion.isActive()).isTrue();

    promotion.setBillerCode("ELECTROCO");
    promotion.setStartsAt(start);
    promotion.setEndsAt(end);
    promotion.setActive(false);

    assertThat(promotion.getBillerCode()).isEqualTo("ELECTROCO");
    assertThat(promotion.getStartsAt()).isEqualTo(start);
    assertThat(promotion.getEndsAt()).isEqualTo(end);
    assertThat(promotion.isActive()).isFalse();
  }
}
