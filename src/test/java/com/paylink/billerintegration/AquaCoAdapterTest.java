package com.paylink.billerintegration;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.paylink.billerintegration.adapter.AquaCoAdapter;
import com.paylink.billerintegration.config.BillerClientProperties;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.BillerStatusQuery;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AquaCoAdapterTest {

  private MockRestServiceServer mockServer;
  private AquaCoAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    mockServer = MockRestServiceServer.bindTo(builder).build();
    BillerClientProperties properties = new BillerClientProperties();
    properties.getAquaco().setUrl("http://localhost:8082");
    adapter = new AquaCoAdapter(builder.build(), properties);
  }

  @Test
  void baA01_inquireSendsSoapEnvelopeAndParsesBigDecimalWithoutXmlLeakage() {
    String soapResp =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><InquireWaterResponse>"
            + "<billerRef>AQA-INQ-100</billerRef><amountDue>250.00</amountDue>"
            + "</InquireWaterResponse></soap:Body></soap:Envelope>";

    mockServer
        .expect(requestTo("http://localhost:8082"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().string(containsString("Envelope")))
        .andExpect(content().string(containsString("WTR-4422")))
        .andRespond(withSuccess(soapResp, MediaType.TEXT_XML));

    BillInquiryResult result =
        adapter.inquire(new BillInquiryCommand("AQUACO", Map.of("accountNumber", "WTR-4422")));

    assertTrue(result.found());
    assertEquals(0, new BigDecimal("250.00").compareTo(result.amountDue()));
    assertEquals("AQA-INQ-100", result.billerReference());
    mockServer.verify();
  }

  @Test
  void baA02_payReturnsConfirmedOnSoapSuccessResponse() {
    String soapResp =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><PayWaterResponse><status>PAID</status>"
            + "<billerRef>AQA-99887766</billerRef><amountDue>250.00</amountDue>"
            + "</PayWaterResponse></soap:Body></soap:Envelope>";

    mockServer
        .expect(requestTo("http://localhost:8082"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().string(containsString("<amount>250.00</amount>")))
        .andRespond(withSuccess(soapResp, MediaType.TEXT_XML));

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-AQA-1",
                "AQUACO",
                Map.of("accountNumber", "WTR-4422"),
                new BigDecimal("250.00")));

    BillerOutcome.Confirmed confirmed = assertInstanceOf(BillerOutcome.Confirmed.class, outcome);
    assertEquals("AQA-99887766", confirmed.externalRef());
    mockServer.verify();
  }

  @Test
  void baA03_payTranslatesHttp200SoapFaultToRefusedWithZeroXmlLeakage() {
    String soapFault =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><soap:Fault>"
            + "<faultcode>OVERPAYMENT</faultcode>"
            + "<faultstring>Payment exceeds bill amount or was rejected</faultstring>"
            + "</soap:Fault></soap:Body></soap:Envelope>";

    mockServer
        .expect(requestTo("http://localhost:8082"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess(soapFault, MediaType.TEXT_XML));

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-AQA-2",
                "AQUACO",
                Map.of("accountNumber", "WTR-4422"),
                new BigDecimal("500.00")));

    BillerOutcome.Refused refused = assertInstanceOf(BillerOutcome.Refused.class, outcome);
    assertEquals("OVERPAYMENT", refused.reasonCode());
    assertEquals("Payment exceeds bill amount or was rejected", refused.message());
    assertFalse(refused.reasonCode().contains("<"));
    assertFalse(refused.message().contains("<"));
    mockServer.verify();
  }

  @Test
  void baA04_payMapsTimeoutToUnknownOutcome() {
    mockServer
        .expect(requestTo("http://localhost:8082"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            request -> {
              throw new SocketTimeoutException("AquaCo read timeout");
            });

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-AQA-3",
                "AQUACO",
                Map.of("accountNumber", "WTR-4422"),
                new BigDecimal("250.00")));

    assertInstanceOf(BillerOutcome.TimedOut.class, outcome);
    mockServer.verify();
  }

  @Test
  void baA05_queryStatusParsesSoapStatusResponses() {
    String paidSoap =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><QueryStatusResponse><status>PAID</status>"
            + "<billerRef>AQA-STAT-1</billerRef></QueryStatusResponse></soap:Body></soap:Envelope>";
    String pendingSoap =
        "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">"
            + "<soap:Body><QueryStatusResponse><status>PENDING</status>"
            + "</QueryStatusResponse></soap:Body></soap:Envelope>";

    mockServer
        .expect(requestTo("http://localhost:8082"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess(paidSoap, MediaType.TEXT_XML));
    mockServer
        .expect(requestTo("http://localhost:8082"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess(pendingSoap, MediaType.TEXT_XML));

    BillerOutcome confirmed = adapter.queryStatus(new BillerStatusQuery("PAY-AQA-1", "AQUACO"));
    BillerOutcome unknown = adapter.queryStatus(new BillerStatusQuery("PAY-AQA-2", "AQUACO"));

    assertEquals(
        "AQA-STAT-1", assertInstanceOf(BillerOutcome.Confirmed.class, confirmed).externalRef());
    assertInstanceOf(BillerOutcome.TimedOut.class, unknown);
    mockServer.verify();
  }
}
