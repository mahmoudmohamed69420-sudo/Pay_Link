package com.paylink.wallet.domain;

import com.paylink.shared.error.BadRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Exact-decimal helpers. Money is BigDecimal everywhere: scale 4 inside, scale 2 at the API. */
public final class Money {

    public static final int DB_SCALE = 4;
    public static final int API_SCALE = 2;

    private Money() {}

    /** A strictly positive amount with at most 4 decimals, normalised to scale 4. */
    public static BigDecimal positive(BigDecimal value) {
        BigDecimal normalised = normalise(value);
        if (normalised.signum() <= 0) {
            throw new BadRequestException("INVALID_AMOUNT", "Amount must be greater than zero");
        }
        return normalised;
    }

    /** An amount of zero or more with at most 4 decimals, normalised to scale 4. */
    public static BigDecimal nonNegative(BigDecimal value) {
        BigDecimal normalised = normalise(value);
        if (normalised.signum() < 0) {
            throw new BadRequestException("INVALID_AMOUNT", "Amount must not be negative");
        }
        return normalised;
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(DB_SCALE);
    }

    /** Scale-2 view for API responses. */
    public static BigDecimal forApi(BigDecimal value) {
        return value.setScale(API_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal normalise(BigDecimal value) {
        if (value == null) {
            throw new BadRequestException("INVALID_AMOUNT", "Amount is required");
        }
        try {
            return value.setScale(DB_SCALE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new BadRequestException(
                    "INVALID_AMOUNT", "Amount must have at most " + DB_SCALE + " decimals");
        }
    }
}
