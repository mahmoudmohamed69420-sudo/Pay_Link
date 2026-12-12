package com.paylink.support.api;

import jakarta.validation.constraints.NotBlank;

/** POST /api/v1/support/accounts/{id}/block. A documented reason is mandatory. */
public record BlockAccountRequest(@NotBlank String reason) {}
