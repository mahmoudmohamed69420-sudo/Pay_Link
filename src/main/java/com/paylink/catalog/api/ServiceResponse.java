package com.paylink.catalog.api;

import com.paylink.shared.contract.ServiceCategory;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ServiceResponse(
        UUID serviceId,
        String name,
        ServiceCategory category,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        boolean active,
        List<InputFieldDto> inputFields) {}
