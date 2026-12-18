package com.paylink.shared.port;

import com.paylink.shared.contract.AccountSnapshot;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Owned by the wallet module. Fraud and support read and change account status through it. */
public interface AccountPort {

    Optional<AccountSnapshot> find(UUID userId);

    /** Like {@link #find} but takes a row lock held until the caller's transaction ends. */
    Optional<AccountSnapshot> findForUpdate(UUID userId);

    /**
     * Block an account. {@code until} is null for a manual block that lasts until someone unblocks.
     * Records history and an audit entry.
     */
    AccountSnapshot block(
            UUID userId, Instant until, String reason, UUID actorId, String actorRole);

    AccountSnapshot unblock(UUID userId, String reason, UUID actorId, String actorRole);
}
