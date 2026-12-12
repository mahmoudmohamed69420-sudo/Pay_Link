package com.paylink.wallet.api;

import com.paylink.shared.contract.VerificationLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** PUT /api/v1/customers/{id}/verification. */
public record UpgradeVerificationRequest(
        @NotNull VerificationLevel targetLevel, @NotBlank String reason) {}
