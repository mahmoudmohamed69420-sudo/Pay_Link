package com.paylink.audit.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_logs")
public class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(updatable = false)
    private UUID actorId;

    @Column(nullable = false, updatable = false)
    private String actorRole;

    @Column(nullable = false, updatable = false)
    private String action;

    @Column(nullable = false, updatable = false)
    private String entityName;

    @Column(updatable = false)
    private UUID entityId;

    @Column(columnDefinition = "TEXT", updatable = false)
    private String beforeState;

    @Column(columnDefinition = "TEXT", updatable = false)
    private String afterState;

    @Column(length = 500, updatable = false)
    private String reason;

    @Column(nullable = false, updatable = false)
    private Instant occurredAt;

    public AuditLogEntity() {}

    public AuditLogEntity(
            UUID actorId,
            String actorRole,
            String action,
            String entityName,
            UUID entityId,
            String beforeState,
            String afterState,
            String reason,
            Instant occurredAt) {
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.action = action;
        this.entityName = entityName;
        this.entityId = entityId;
        this.beforeState = beforeState;
        this.afterState = afterState;
        this.reason = reason;
        this.occurredAt = occurredAt != null ? occurredAt : Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getActorId() { return actorId; }
    public String getActorRole() { return actorRole; }
    public String getAction() { return action; }
    public String getEntityName() { return entityName; }
    public UUID getEntityId() { return entityId; }
    public String getBeforeState() { return beforeState; }
    public String getAfterState() { return afterState; }
    public String getReason() { return reason; }
    public Instant getOccurredAt() { return occurredAt; }
}
