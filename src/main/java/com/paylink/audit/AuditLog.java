package com.paylink.audit;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String action;
    private String actor;
    private Instant timestamp = Instant.now();

    public AuditLog() {}
    public AuditLog(String action, String actor) {
        this.action = action;
        this.actor = actor;
    }
}
