package com.paylink.reconciliation.api;

import com.paylink.reconciliation.domain.ReconciliationDiscrepancyEntity;
import com.paylink.reconciliation.service.ReconciliationService;
import com.paylink.reconciliation.service.ReconciliationService.BillerSettlementItem;
import com.paylink.reconciliation.service.ReconciliationService.InternalPaymentSnapshot;
import com.paylink.reconciliation.service.ReconciliationService.ReconciliationSummary;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    public record SettlementUploadRequest(
            String billerCode,
            LocalDate settlementDate,
            Map<String, InternalPaymentSnapshot> internalPayments,
            List<BillerSettlementItem> billerItems) {}

    @PostMapping("/run")
    public ReconciliationSummary runReconciliation(@RequestBody SettlementUploadRequest request) {
        return reconciliationService.reconcileSettlement(
                request.billerCode(),
                request.settlementDate() != null ? request.settlementDate() : LocalDate.now(),
                request.internalPayments() != null ? request.internalPayments() : Map.of(),
                request.billerItems() != null ? request.billerItems() : List.of());
    }

    @GetMapping("/discrepancies")
    public List<ReconciliationDiscrepancyEntity> getOpenDiscrepancies() {
        return reconciliationService.getOpenDiscrepancies();
    }
}
