package com.paylink.reconciliation.service;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.*;

@Service
public class ReconciliationService {
    public List<String> reconcile(Map<String, BigDecimal> internal, Map<String, BigDecimal> bank) {
        List<String> discrepancies = new ArrayList<>();
        for (var entry : bank.entrySet()) {
            String txId = entry.getKey();
            BigDecimal bankAmt = entry.getValue();
            if (!internal.containsKey(txId)) {
                discrepancies.add(txId + ": MISSING_INTERNAL");
            } else if (internal.get(txId).compareTo(bankAmt) != 0) {
                discrepancies.add(txId + ": AMOUNT_MISMATCH");
            }
        }
        return discrepancies;
    }
}
