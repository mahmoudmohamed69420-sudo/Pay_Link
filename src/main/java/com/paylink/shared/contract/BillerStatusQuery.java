package com.paylink.shared.contract;

/** Re-query the status of a payment that ended in Unknown. */
public record BillerStatusQuery(String paymentReference, String billerCode) {}
