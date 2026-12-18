package com.paylink.wallet.domain;

import com.paylink.shared.error.BadRequestException;

/** Normalises Egyptian mobile numbers to the canonical form +20XXXXXXXXXX. */
public final class PhoneNumber {

    private PhoneNumber() {}

    /**
     * Accepts 01xxxxxxxxx, +201xxxxxxxxx or 1xxxxxxxxx and returns +201xxxxxxxxx, so the same
     * phone cannot be registered twice in different spellings.
     */
    public static String normalise(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("INVALID_PHONE", "Phone number is required");
        }
        String digits = raw.trim();
        if (digits.startsWith("+20")) {
            digits = digits.substring(3);
        } else if (digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        if (!digits.matches("1[0125]\\d{8}")) {
            throw new BadRequestException("INVALID_PHONE", "Invalid Egyptian mobile number");
        }
        return "+20" + digits;
    }
}
