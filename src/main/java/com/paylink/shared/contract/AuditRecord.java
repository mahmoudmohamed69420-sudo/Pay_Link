package com.paylink.shared.contract;

import java.time.Instant;
import java.util.UUID;

/** One audit log row: who, when, what, and why. Before/after are JSON strings. */
public record AuditRecord(
        UUID actorId,
        String actorRole,
        String action,
        String entityName,
        UUID entityId,
        String beforeState,
        String afterState,
        String reason,
        Instant occurredAt) {}
