package com.paylink.reconciliation.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "reconciliation_discrepancies")
public class ReconciliationDiscrepancy {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String transactionRef;
    private BigDecimal expectedAmount;
    private BigDecimal actualAmount;
    private String reason; // e.g., "AMOUNT_MISMATCH" or "MISSING_IN_LEDGER"
}
