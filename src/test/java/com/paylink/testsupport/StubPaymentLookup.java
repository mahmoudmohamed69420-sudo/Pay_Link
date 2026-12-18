package com.paylink.testsupport;

import com.paylink.shared.contract.PaymentSnapshot;
import com.paylink.shared.port.PaymentLookupPort;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Configurable in-memory payment lookup for integration tests. */
public class StubPaymentLookup implements PaymentLookupPort {

    private final Map<String, PaymentSnapshot> payments = new ConcurrentHashMap<>();

    @Override
    public Optional<PaymentSnapshot> findByReference(String reference) {
        return Optional.ofNullable(payments.get(reference));
    }

    public void put(PaymentSnapshot payment) {
        payments.put(payment.reference(), payment);
    }

    public void clear() {
        payments.clear();
    }
}
