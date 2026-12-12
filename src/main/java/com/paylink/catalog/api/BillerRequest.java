package com.paylink.catalog.api;

import com.paylink.shared.contract.IntegrationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Admin: add or edit a biller. Disabling is {@code active = false}. */
public record BillerRequest(
        @NotBlank String name,
        @NotBlank String code,
        @NotNull IntegrationType integrationType,
        boolean active) {}
