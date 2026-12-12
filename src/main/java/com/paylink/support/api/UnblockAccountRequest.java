package com.paylink.support.api;

import jakarta.validation.constraints.NotBlank;

/** POST /api/v1/support/accounts/{id}/unblock. */
public record UnblockAccountRequest(@NotBlank String reason) {}
