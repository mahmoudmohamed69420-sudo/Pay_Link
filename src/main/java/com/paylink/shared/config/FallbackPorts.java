package com.paylink.shared.config;

import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.PaymentSnapshot;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.port.PaymentLookupPort;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Fallback;

/**
 * Stand-ins so the application starts while the audit and payment modules are still on other
 * branches. {@code @Fallback} beans lose to any real implementation, so nothing needs removing
 * when those modules land; delete this class once they have.
 */
@Configuration
public class FallbackPorts {

    private static final Logger LOG = LoggerFactory.getLogger("audit");

    @Bean
    @Fallback
    public AuditPort loggingAuditPort() {
        return (AuditRecord record) ->
                LOG.info(
                        "AUDIT actor={} role={} action={} entity={}/{} reason={}",
                        record.actorId(),
                        record.actorRole(),
                        record.action(),
                        record.entityName(),
                        record.entityId(),
                        record.reason());
    }

    @Bean
    @Fallback
    public PaymentLookupPort emptyPaymentLookup() {
        return (String reference) -> Optional.<PaymentSnapshot>empty();
    }
}
