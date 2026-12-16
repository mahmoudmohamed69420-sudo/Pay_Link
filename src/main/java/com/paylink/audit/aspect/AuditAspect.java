package com.paylink.audit.aspect;

import com.paylink.audit.annotation.Audited;
import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.port.AuditPort;
import java.time.Instant;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AuditAspect {

    private final AuditPort auditPort;

    public AuditAspect(AuditPort auditPort) {
        this.auditPort = auditPort;
    }

    @AfterReturning(pointcut = "@annotation(audited)", returning = "result")
    public void recordAuditedAction(JoinPoint joinPoint, Audited audited, Object result) {
        String afterStateJson = result != null ? result.toString() : "null";
        AuditRecord record = new AuditRecord(
                null,
                "SYSTEM",
                audited.action(),
                audited.entityName(),
                null,
                null,
                afterStateJson,
                "Annotated operation executed",
                Instant.now());
        auditPort.record(record);
    }
}
