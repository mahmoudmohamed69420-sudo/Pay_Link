package com.paylink.payment.api;

import com.paylink.shared.contract.UserRole;
import java.util.UUID;

/** Authenticated actor identity resolved for payment endpoints. */
public record CurrentActor(UUID userId, UserRole role) {}
