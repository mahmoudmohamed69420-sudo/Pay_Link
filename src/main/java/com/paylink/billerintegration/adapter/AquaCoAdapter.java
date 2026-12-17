package com.paylink.billerintegration.adapter;

import com.paylink.billerintegration.config.BillerClientProperties;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.BillerStatusQuery;
import com.paylink.shared.port.BillerPort;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** AquaCo SOAP/XML biller adapter. */
@Component
public class AquaCoAdapter implements BillerPort {

  public static final String BILLER_CODE = "AQUACO";

  public AquaCoAdapter(RestClient restClient, BillerClientProperties properties) {}

  @Override
  public String billerCode() {
    return BILLER_CODE;
  }

  @Override
  public BillInquiryResult inquire(BillInquiryCommand command) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  @Override
  public BillerOutcome pay(BillerPayCommand command) {
    throw new UnsupportedOperationException("Not implemented yet");
  }

  @Override
  public BillerOutcome queryStatus(BillerStatusQuery query) {
    throw new UnsupportedOperationException("Not implemented yet");
  }
}
