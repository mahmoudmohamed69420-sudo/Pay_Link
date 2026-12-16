package com.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.paylink.reconciliation.domain.ReconciliationDiscrepancyEntity;
import com.paylink.reconciliation.domain.ReconciliationRunEntity;
import com.paylink.reconciliation.repository.ReconciliationDiscrepancyRepository;
import com.paylink.reconciliation.repository.ReconciliationRunRepository;
import com.paylink.reconciliation.service.ReconciliationService;
import com.paylink.reconciliation.service.ReconciliationService.BillerSettlementItem;
import com.paylink.reconciliation.service.ReconciliationService.InternalPaymentSnapshot;
import com.paylink.reconciliation.service.ReconciliationService.ReconciliationSummary;
import com.paylink.shared.contract.PaymentState;
import com.paylink.shared.port.AuditPort;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReconciliationDiscrepancyTest {

    @Mock
    private ReconciliationRunRepository runRepository;

    @Mock
    private ReconciliationDiscrepancyRepository discrepancyRepository;

    @Mock
    private AuditPort auditPort;

    @InjectMocks
    private ReconciliationService reconciliationService;

    @BeforeEach
    void setUp() {
        when(runRepository.save(any(ReconciliationRunEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    // Hard Case #7 & US-23: Flags REF-909 settled at biller while FAILED in PayLink, and resolves UNKNOWN
    @Test
    void shouldFlagStateConflictAndResolveUnknownPayments() {
        Map<String, InternalPaymentSnapshot> internal = Map.of(
                "REF-100", new InternalPaymentSnapshot(
                        UUID.randomUUID(), "REF-100", PaymentState.COMPLETED, new BigDecimal("352.50")),
                "REF-505", new InternalPaymentSnapshot(
                        UUID.randomUUID(), "REF-505", PaymentState.UNKNOWN, new BigDecimal("100.00")),
                "REF-909", new InternalPaymentSnapshot(
                        UUID.randomUUID(), "REF-909", PaymentState.FAILED, new BigDecimal("250.00")));

        List<BillerSettlementItem> billerItems = List.of(
                new BillerSettlementItem("REF-100", "PAID", new BigDecimal("352.50")),
                new BillerSettlementItem("REF-505", "PAID", new BigDecimal("100.00")),
                new BillerSettlementItem("REF-909", "PAID", new BigDecimal("250.00")));

        ReconciliationSummary summary = reconciliationService.reconcileSettlement(
                "ELECTRO_CO", LocalDate.now(), internal, billerItems);

        assertEquals(3, summary.totalRecords());
        assertEquals(1, summary.matchedCount());
        assertEquals(1, summary.resolvedUnknownCount());
        assertEquals(1, summary.discrepancies().size());

        ReconciliationDiscrepancyEntity conflict = summary.discrepancies().get(0);
        assertEquals("REF-909", conflict.getPaymentReference());
        assertEquals("FAILED", conflict.getInternalState());
        assertEquals("PAID", conflict.getBillerState());
        assertEquals("STATE_CONFLICT", conflict.getDiscrepancyType());

        // Verify resolving UNKNOWN payment recorded an immutable audit log
        verify(auditPort, times(1)).record(any());
    }
}
