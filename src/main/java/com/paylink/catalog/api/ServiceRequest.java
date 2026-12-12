package com.paylink.catalog.api;

import com.paylink.shared.contract.ServiceCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/** Admin: create or edit a service under a biller. */
public record ServiceRequest(
        @NotBlank String name,
        @NotNull ServiceCategory category,
        @NotNull @DecimalMin("0.01") BigDecimal minAmount,
        @NotNull @DecimalMin("0.01") BigDecimal maxAmount,
        boolean active,
        @NotEmpty List<@Valid InputFieldDto> inputFields) {}
