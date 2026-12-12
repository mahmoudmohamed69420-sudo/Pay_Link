package com.paylink.shared.port;

import com.paylink.shared.contract.CaptureRequest;
import com.paylink.shared.contract.HoldRequest;
import com.paylink.shared.contract.HoldResult;
import com.paylink.shared.contract.ReleaseRequest;
import com.paylink.shared.contract.WalletBalance;
import java.util.UUID;

/** Owned by the wallet module. Every method changes balances only through ledger entries. */
public interface WalletPort {

    /** Atomically move available to held. Must commit before any biller call is made. */
    HoldResult holdFunds(HoldRequest request);

    /** Convert a hold to a final charge; credits fee income and any agent commission. */
    void captureHold(CaptureRequest request);

    /** Return held money to available. Only called after a confirmed Failed. */
    void releaseHold(ReleaseRequest request);

    WalletBalance getBalance(UUID customerId);
}
