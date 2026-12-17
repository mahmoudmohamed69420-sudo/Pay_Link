package com.paylink.billerintegration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.billerintegration.adapter.TopUpNetAdapter;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TopUpNetAdapterTest {

  private MockRestServiceServer mockServer;
  private TopUpNetAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    mockServer = MockRestServiceServer.bindTo(builder).build();
    BillerClientProperties properties = new BillerClientProperties();
    properties.getTopupnet().setUrl("http://localhost:8083");
    properties.getTopupnet().setCallbackUrl("http://localhost:8080/api/v1/callbacks/topupnet");
    adapter = new TopUpNetAdapter(builder.build(), properties, new ObjectMapper());
  }

  @Test
  void baT01_inquireHandlesUnsupportedLiveInquiryCleanly() {
    BillInquiryResult result =
        adapter.inquire(new BillInquiryCommand("TOPUPNET", Map.of("phoneNumber", "01012345678")));

    assertFalse(result.found());
    assertNull(result.amountDue());
    mockServer.verify();
  }

  @Test
  void baT02_payReturnsAcceptedOutcomeOn202Accepted() {
    mockServer
        .expect(requestTo("http://localhost:8083/pay"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withStatus(HttpStatus.ACCEPTED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"status\":\"accepted\",\"reference\":\"PAY-TOP-1\"}"));

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-TOP-1",
                "TOPUPNET",
                Map.of("phoneNumber", "01012345678"),
                new BigDecimal("50.00")));

    BillerOutcome.Accepted accepted = assertInstanceOf(BillerOutcome.Accepted.class, outcome);
    assertEquals("PAY-TOP-1", accepted.externalRef());
    mockServer.verify();
  }

  @Test
  void baT03_payReturnsRefusedOutcomeOnImmediateRefusal() {
    mockServer
        .expect(requestTo("http://localhost:8083/pay"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"status\":\"failed\",\"error\":\"INVALID_SUBSCRIBER\"}"));

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-TOP-2",
                "TOPUPNET",
                Map.of("phoneNumber", "01012345678"),
                new BigDecimal("50.00")));

    BillerOutcome.Refused refused = assertInstanceOf(BillerOutcome.Refused.class, outcome);
    assertEquals("INVALID_SUBSCRIBER", refused.reasonCode());
    mockServer.verify();
  }

  @Test
  void baT04_payMapsTimeoutToUnknownOutcome() {
    mockServer
        .expect(requestTo("http://localhost:8083/pay"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            request -> {
              throw new SocketTimeoutException("TopUpNet read timeout");
            });

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-TOP-3",
                "TOPUPNET",
                Map.of("phoneNumber", "01012345678"),
                new BigDecimal("50.00")));

    assertInstanceOf(BillerOutcome.TimedOut.class, outcome);
    mockServer.verify();
  }

  @Test
  void baT05_queryStatusMapsSuccessFailedAndPendingOutcomes() {
    mockServer
        .expect(requestTo("http://localhost:8083/status/PAY-TOP-1"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                "{\"status\":\"success\",\"reference\":\"PAY-TOP-1\",\"externalTxId\":\"TX-101\"}",
                MediaType.APPLICATION_JSON));
    mockServer
        .expect(requestTo("http://localhost:8083/status/PAY-TOP-2"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                "{\"status\":\"failed\",\"error\":\"GATEWAY_DECLINED\"}",
                MediaType.APPLICATION_JSON));
    mockServer
        .expect(requestTo("http://localhost:8083/status/PAY-TOP-3"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                "{\"status\":\"pending\",\"reference\":\"PAY-TOP-3\"}",
                MediaType.APPLICATION_JSON));

    BillerOutcome confirmed = adapter.queryStatus(new BillerStatusQuery("PAY-TOP-1", "TOPUPNET"));
    BillerOutcome refused = adapter.queryStatus(new BillerStatusQuery("PAY-TOP-2", "TOPUPNET"));
    BillerOutcome pending = adapter.queryStatus(new BillerStatusQuery("PAY-TOP-3", "TOPUPNET"));

    assertEquals(
        "TX-101", assertInstanceOf(BillerOutcome.Confirmed.class, confirmed).externalRef());
    assertEquals(
        "GATEWAY_DECLINED", assertInstanceOf(BillerOutcome.Refused.class, refused).reasonCode());
    assertEquals(
        "PAY-TOP-3", assertInstanceOf(BillerOutcome.Accepted.class, pending).externalRef());
    mockServer.verify();
  }
}
