package com.paylink.testsupport;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * The doubles implement the real ports and are marked {@code @Primary} so they win over both the
 * real module beans and the {@code @Fallback} stand-ins in FallbackPorts during integration tests.
 */
@TestConfiguration
public class TestPorts {

  @Bean
  @Primary
  public RecordingAuditPort recordingAuditPort() {
    return new RecordingAuditPort();
  }

  @Bean
  @Primary
  public StubPaymentLookup stubPaymentLookup() {
    return new StubPaymentLookup();
  }
}
