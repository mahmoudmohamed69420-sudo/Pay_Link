package com.paylink.shared.contract;

import java.time.Instant;
import java.util.List;

/** The one error body every endpoint returns, so clients parse errors a single way. */
public record ApiError(
        String code, String message, Instant timestamp, List<FieldViolation> fieldErrors) {

    /** One invalid request field. */
    public record FieldViolation(String field, String message) {}
}
