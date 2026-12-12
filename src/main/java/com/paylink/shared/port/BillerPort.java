package com.paylink.shared.port;

import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.BillerStatusQuery;

/**
 * Implemented once per biller (the Adapter). A factory in the billerintegration module picks the
 * adapter by {@link #billerCode()}. Nothing outside that module may know a biller's wire format.
 */
public interface BillerPort {

    String billerCode();

    BillInquiryResult inquire(BillInquiryCommand command);

    BillerOutcome pay(BillerPayCommand command);

    BillerOutcome queryStatus(BillerStatusQuery query);
}
