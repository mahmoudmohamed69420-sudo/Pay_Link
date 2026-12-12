package com.paylink.shared.contract;

import java.util.Map;

/** Ask a biller what a customer owes. Amounts are always EGP, never piasters. */
public record BillInquiryCommand(String billerCode, Map<String, String> inputFields) {}
