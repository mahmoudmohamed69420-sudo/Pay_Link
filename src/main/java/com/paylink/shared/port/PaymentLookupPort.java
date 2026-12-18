package com.paylink.shared.port;

import com.paylink.shared.contract.PaymentSnapshot;
import java.util.Optional;

/** Owned by the payment module. Lets support read a payment without touching its tables. */
public interface PaymentLookupPort {

    Optional<PaymentSnapshot> findByReference(String reference);
}
