package com.paylink.shared.contract;

import java.math.BigDecimal;

/** Biller's answer to an inquiry, already translated to canonical EGP. */
public record BillInquiryResult(
        boolean found, BigDecimal amountDue, String billerReference, String errorMessage) {}
