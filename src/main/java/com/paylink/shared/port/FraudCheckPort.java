package com.paylink.shared.port;

import com.paylink.shared.contract.FraudCheckRequest;
import com.paylink.shared.contract.FraudDecision;

/** Owned by the wallet/fraud module. Runs the chain of responsibility. */
public interface FraudCheckPort {

    FraudDecision check(FraudCheckRequest request);
}
