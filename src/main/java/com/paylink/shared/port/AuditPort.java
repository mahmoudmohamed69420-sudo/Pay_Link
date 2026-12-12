package com.paylink.shared.port;

import com.paylink.shared.contract.AuditRecord;

/** Owned by the audit module. Append only: there is no update or delete. */
public interface AuditPort {

    void record(AuditRecord record);
}
