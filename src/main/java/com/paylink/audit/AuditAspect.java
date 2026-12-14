package com.paylink.audit;

import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AuditAspect {
    private final AuditService auditService;

    public AuditAspect(AuditService auditService) {
        this.auditService = auditService;
    }

    @AfterReturning("@annotation(audited)")
    public void logAction(Audited audited) {
        auditService.record(audited.action(), "SYSTEM_USER");
    }
}
