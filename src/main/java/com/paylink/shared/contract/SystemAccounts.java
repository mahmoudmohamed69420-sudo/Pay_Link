package com.paylink.shared.contract;

import java.util.UUID;

/**
 * Fixed identities created by migration V1. The house account owns PayLink's fee-income wallet and
 * is the actor recorded for system-initiated actions.
 */
public final class SystemAccounts {

    public static final UUID HOUSE_USER_ID =
            UUID.fromString("00000000-0000-0000-0000-00000000f001");
    public static final UUID HOUSE_WALLET_ID =
            UUID.fromString("00000000-0000-0000-0000-00000000f002");
    public static final String SYSTEM_ROLE = "SYSTEM";

    private SystemAccounts() {}
}
