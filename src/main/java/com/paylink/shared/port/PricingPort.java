package com.paylink.shared.port;

import com.paylink.shared.contract.FeeQuote;
import com.paylink.shared.contract.FeeRequest;
import java.math.BigDecimal;

/** Owned by the pricing module. Rules come from the database, not from code. */
public interface PricingPort {

    FeeQuote calculateFee(FeeRequest request);

    /** 40 percent of the service fee, rounded HALF_UP. */
    BigDecimal calculateAgentCommission(BigDecimal serviceFee);
}
