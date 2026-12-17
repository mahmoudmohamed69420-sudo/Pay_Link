package com.paylink.testsupport;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * The doubles implement the real ports and are ordinary beans, so they win over the {@code
 * @Fallback} stand-ins in FallbackPorts and are injected wherever a port is needed.
 */
@TestConfiguration
public class TestPorts {

    @Bean
    public RecordingAuditPort recordingAuditPort() {
        return new RecordingAuditPort();
    }

    @Bean
    public StubPaymentLookup stubPaymentLookup() {
        return new StubPaymentLookup();
    }
}
