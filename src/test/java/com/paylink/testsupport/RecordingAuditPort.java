package com.paylink.testsupport;

import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.port.AuditPort;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/** Test double for the audit module: keeps every record so tests can assert on it. */
public class RecordingAuditPort implements AuditPort {

    private final List<AuditRecord> records = new CopyOnWriteArrayList<>();

    @Override
    public void record(AuditRecord record) {
        records.add(record);
    }

    public List<AuditRecord> forEntity(UUID entityId) {
        return records.stream().filter(r -> entityId.equals(r.entityId())).toList();
    }

    public List<AuditRecord> withAction(String action) {
        return records.stream().filter(r -> action.equals(r.action())).toList();
    }
}
