package com.paylink.reconciliation.service;

import com.paylink.reconciliation.domain.ReconciliationDiscrepancyEntity;
import com.paylink.reconciliation.domain.ReconciliationRunEntity;
import com.paylink.reconciliation.repository.ReconciliationDiscrepancyRepository;
import com.paylink.reconciliation.repository.ReconciliationRunRepository;
import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.PaymentState;
import com.paylink.shared.port.AuditPort;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconciliationService {

    public record InternalPaymentSnapshot(
            UUID paymentId,
            String paymentReference,
            PaymentState state,
            BigDecimal amount) {}

    public record BillerSettlementItem(
            String paymentReference,
            String billerStatus,
            BigDecimal settledAmount) {}

    public record ReconciliationSummary(
            UUID runId,
            int totalRecords,
            int matchedCount,
            int resolvedUnknownCount,
            List<ReconciliationDiscrepancyEntity> discrepancies) {}

    private final ReconciliationRunRepository runRepository;
    private final ReconciliationDiscrepancyRepository discrepancyRepository;
    private final AuditPort auditPort;

    public ReconciliationService(
            ReconciliationRunRepository runRepository,
            ReconciliationDiscrepancyRepository discrepancyRepository,
            AuditPort auditPort) {
        this.runRepository = runRepository;
        this.discrepancyRepository = discrepancyRepository;
        this.auditPort = auditPort;
    }

    @Transactional
    public ReconciliationSummary reconcileSettlement(
            String billerCode,
            LocalDate settlementDate,
            Map<String, InternalPaymentSnapshot> internalByRef,
            List<BillerSettlementItem> billerItems) {

        ReconciliationRunEntity run = new ReconciliationRunEntity();
        run.setBillerCode(billerCode);
        run.setSettlementDate(settlementDate);
        run.setTotalRecords(billerItems.size());
        run = runRepository.save(run);

        int matched = 0;
        int resolvedUnknown = 0;
        List<ReconciliationDiscrepancyEntity> flagged = new ArrayList<>();

        for (BillerSettlementItem item : billerItems) {
            InternalPaymentSnapshot internal = internalByRef.get(item.paymentReference());
            String billerStatus = item.billerStatus().toUpperCase();

            // Case 1: Present at biller but missing in PayLink
            if (internal == null) {
                flagged.add(saveDiscrepancy(
                        run.getId(),
                        item.paymentReference(),
                        "MISSING",
                        billerStatus,
                        null,
                        item.settledAmount(),
                        "MISSING_IN_PAYLINK"));
                continue;
            }

            // Case 2: Resolve UNKNOWN payment in PayLink based on biller settlement outcome
            if (internal.state() == PaymentState.UNKNOWN) {
                PaymentState resolvedState = "PAID".equals(billerStatus)
                        ? PaymentState.COMPLETED
                        : PaymentState.REFUNDED;

                resolvedUnknown++;
                auditPort.record(new AuditRecord(
                        null,
                        "SYSTEM_RECON",
                        "RESOLVE_UNKNOWN_PAYMENT",
                        "Payment",
                        internal.paymentId(),
                        "{\"state\":\"UNKNOWN\"}",
                        "{\"state\":\"" + resolvedState.name() + "\"}",
                        "Nightly settlement file confirmed " + billerStatus,
                        Instant.now()));
                continue;
            }

            // Case 3: Hard Case #7 — Biller says PAID, but PayLink already marked FAILED or REFUNDED
            if ("PAID".equals(billerStatus)
                    && (internal.state() == PaymentState.FAILED || internal.state() == PaymentState.REFUNDED)) {
                flagged.add(saveDiscrepancy(
                        run.getId(),
                        item.paymentReference(),
                        internal.state().name(),
                        billerStatus,
                        internal.amount(),
                        item.settledAmount(),
                        "STATE_CONFLICT"));
                continue;
            }

            // Case 4: Amount mismatch
            if (internal.amount().compareTo(item.settledAmount()) != 0) {
                flagged.add(saveDiscrepancy(
                        run.getId(),
                        item.paymentReference(),
                        internal.state().name(),
                        billerStatus,
                        internal.amount(),
                        item.settledAmount(),
                        "AMOUNT_MISMATCH"));
                continue;
            }

            matched++;
        }

        run.setMatchedCount(matched);
        run.setResolvedUnknownCount(resolvedUnknown);
        run.setDiscrepancyCount(flagged.size());
        runRepository.save(run);

        return new ReconciliationSummary(run.getId(), billerItems.size(), matched, resolvedUnknown, flagged);
    }

    @Transactional(readOnly = true)
    public List<ReconciliationDiscrepancyEntity> getOpenDiscrepancies() {
        return discrepancyRepository.findByResolvedFalseOrderByFlaggedAtDesc();
    }

    private ReconciliationDiscrepancyEntity saveDiscrepancy(
            UUID runId,
            String ref,
            String internalState,
            String billerState,
            BigDecimal internalAmount,
            BigDecimal billerAmount,
            String type) {
        ReconciliationDiscrepancyEntity entity = new ReconciliationDiscrepancyEntity();
        entity.setRunId(runId);
        entity.setPaymentReference(ref);
        entity.setInternalState(internalState);
        entity.setBillerState(billerState);
        entity.setInternalAmount(internalAmount);
        entity.setBillerAmount(billerAmount);
        entity.setDiscrepancyType(type);
        return discrepancyRepository.save(entity);
    }
}
