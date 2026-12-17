package com.paylink.shared.web;

import com.paylink.shared.contract.UserRole;
import com.paylink.shared.error.ForbiddenException;
import java.util.Arrays;
import java.util.UUID;

/** The authenticated caller of a request. */
public record CurrentUser(UUID id, UserRole role) {

    /** Throws 403 unless the caller has one of the given roles. */
    public void requireRole(UserRole... allowed) {
        if (!Arrays.asList(allowed).contains(role)) {
            throw new ForbiddenException(
                    "FORBIDDEN", "Role " + role + " is not allowed to perform this action");
        }
    }

    public boolean hasRole(UserRole... roles) {
        return Arrays.asList(roles).contains(role);
    }
}
