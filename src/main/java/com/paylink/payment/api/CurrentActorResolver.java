package com.paylink.payment.api;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Resolves the caller identity and role for payment endpoints.
 *
 * <p>TODO(auth-adr): Interim boundary inside {@code com.paylink.payment} until the platform Auth
 * ADR / JWT security module lands.
 */
public interface CurrentActorResolver {

  CurrentActor resolve(HttpServletRequest request);
}
