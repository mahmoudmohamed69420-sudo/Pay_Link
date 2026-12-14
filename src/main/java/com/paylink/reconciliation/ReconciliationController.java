package com.paylink.reconciliation;

import com.paylink.reconciliation.service.ReconciliationService;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/admin/reconciliation")
public class ReconciliationController {
    private final ReconciliationService service;

    public ReconciliationController(ReconciliationService service) {
        this.service = service;
    }

    @PostMapping("/run")
    public List<String> triggerReconciliation(@RequestBody Map<String, BigDecimal> bankRecords) {
        return service.reconcile(Collections.emptyMap(), bankRecords);
    }
}
