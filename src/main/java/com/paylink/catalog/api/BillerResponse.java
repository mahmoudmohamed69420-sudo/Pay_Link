package com.paylink.catalog.api;

import com.paylink.shared.contract.IntegrationType;
import java.util.List;
import java.util.UUID;

/** GET /api/v1/billers returns only active billers and active services. */
public record BillerResponse(
        UUID billerId,
        String name,
        String code,
        IntegrationType integrationType,
        boolean active,
        List<ServiceResponse> services) {}
