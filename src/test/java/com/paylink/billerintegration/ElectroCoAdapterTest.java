package com.paylink.billerintegration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.billerintegration.adapter.ElectroCoAdapter;
import com.paylink.billerintegration.config.BillerClientProperties;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.BillerStatusQuery;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ElectroCoAdapterTest {

  private MockRestServiceServer mockServer;
  private ElectroCoAdapter adapter;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    mockServer = MockRestServiceServer.bindTo(builder).build();
    BillerClientProperties properties = new BillerClientProperties();
    properties.getElectroco().setUrl("http://localhost:8081");
    adapter = new ElectroCoAdapter(builder.build(), properties, new ObjectMapper());
  }

  @Test
  void baE01_inquireParsesAmountAccuratelyAsBigDecimal() {
    mockServer
        .expect(requestTo("http://localhost:8081/inquiry?meter=MTR-1001"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                "{\"meterNumber\":\"MTR-1001\",\"amount\":\"350.00\",\"currency\":\"EGP\"}",
                MediaType.APPLICATION_JSON));

    BillInquiryResult result =
        adapter.inquire(new BillInquiryCommand("ELECTROCO", Map.of("meterNumber", "MTR-1001")));

    assertTrue(result.found());
    assertEquals(0, new BigDecimal("350.00").compareTo(result.amountDue()));
    assertEquals("MTR-1001", result.billerReference());
    mockServer.verify();
  }

  @Test
  void baE02_payReturnsConfirmedOutcomeOn2xx() {
    mockServer
        .expect(requestTo("http://localhost:8081/pay"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                "{\"status\":\"PAID\",\"billerRef\":\"ELC-AB12CD34\"}",
                MediaType.APPLICATION_JSON));

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-001",
                "ELECTROCO",
                Map.of("meterNumber", "MTR-1001"),
                new BigDecimal("350.00")));

    BillerOutcome.Confirmed confirmed = assertInstanceOf(BillerOutcome.Confirmed.class, outcome);
    assertEquals("ELC-AB12CD34", confirmed.externalRef());
    mockServer.verify();
  }

  @Test
  void baE03_payReturnsRefusedOutcomeOnBillerRejection() {
    mockServer
        .expect(requestTo("http://localhost:8081/pay"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"status\":\"FAILED\",\"error\":\"MOCK_REFUSED\"}"));

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-002",
                "ELECTROCO",
                Map.of("meterNumber", "MTR-1001"),
                new BigDecimal("350.00")));

    BillerOutcome.Refused refused = assertInstanceOf(BillerOutcome.Refused.class, outcome);
    assertEquals("MOCK_REFUSED", refused.reasonCode());
    mockServer.verify();
  }

  @Test
  void baE04_payMapsReadTimeoutToUnknownOutcome() {
    mockServer
        .expect(requestTo("http://localhost:8081/pay"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            request -> {
              throw new SocketTimeoutException("Read timed out after 10000ms");
            });

    BillerOutcome outcome =
        adapter.pay(
            new BillerPayCommand(
                "PAY-003",
                "ELECTROCO",
                Map.of("meterNumber", "MTR-1001"),
                new BigDecimal("350.00")));

    assertInstanceOf(BillerOutcome.TimedOut.class, outcome);
    mockServer.verify();
  }

  @Test
  void baE05_queryStatusMapsSuccessFailedAndUnknownOutcomes() {
    mockServer
        .expect(requestTo("http://localhost:8081/status/PAY-101"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                "{\"status\":\"PAID\",\"billerRef\":\"ELC-9999\"}", MediaType.APPLICATION_JSON));
    mockServer
        .expect(requestTo("http://localhost:8081/status/PAY-102"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                "{\"status\":\"FAILED\",\"error\":\"METER_LOCKED\"}", MediaType.APPLICATION_JSON));
    mockServer
        .expect(requestTo("http://localhost:8081/status/PAY-103"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("{\"status\":\"PENDING\"}", MediaType.APPLICATION_JSON));

    BillerOutcome confirmed = adapter.queryStatus(new BillerStatusQuery("PAY-101", "ELECTROCO"));
    BillerOutcome refused = adapter.queryStatus(new BillerStatusQuery("PAY-102", "ELECTROCO"));
    BillerOutcome unknown = adapter.queryStatus(new BillerStatusQuery("PAY-103", "ELECTROCO"));

    assertEquals(
        "ELC-9999", assertInstanceOf(BillerOutcome.Confirmed.class, confirmed).externalRef());
    assertEquals(
        "METER_LOCKED", assertInstanceOf(BillerOutcome.Refused.class, refused).reasonCode());
    assertInstanceOf(BillerOutcome.TimedOut.class, unknown);
    mockServer.verify();
  }

  @Test
  void baE06_clientPropertiesDefaultsTimeoutToTenSeconds() {
    BillerClientProperties defaults = new BillerClientProperties();

    assertEquals(Duration.ofSeconds(10), defaults.getTimeout());
  }
}
