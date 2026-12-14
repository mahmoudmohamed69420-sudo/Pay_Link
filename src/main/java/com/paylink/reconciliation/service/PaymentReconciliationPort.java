package com.paylink.reconciliation.service;

import java.math.BigDecimal;
import java.util.Map;

public interface PaymentReconciliationPort {
    Map<String, BigDecimal> getCompletedPaymentsForDate(String date);
}
