package com.paylink.billerintegration.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.billerintegration.config.BillerClientProperties;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.BillerStatusQuery;
import com.paylink.shared.port.BillerPort;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** TopUpNet async REST/JSON biller adapter. */
@Component
public class TopUpNetAdapter implements BillerPort {

  public static final String BILLER_CODE = "TOPUPNET";

  private final RestClient restClient;
  private final BillerClientProperties properties;
  private final ObjectMapper objectMapper;

  public TopUpNetAdapter(
      RestClient restClient, BillerClientProperties properties, ObjectMapper objectMapper) {
    this.restClient = restClient;
    this.properties = properties;
    this.objectMapper = objectMapper;
  }

  @Override
  public String billerCode() {
    return BILLER_CODE;
  }

  @Override
  public BillInquiryResult inquire(BillInquiryCommand command) {
    return new BillInquiryResult(false, null, null, "Live inquiry is not supported by TopUpNet");
  }

  @Override
  public BillerOutcome pay(BillerPayCommand command) {
    String url = properties.getTopupnet().getUrl() + "/pay";
    Map<String, Object> payload = new HashMap<>();
    payload.put("reference", command.paymentReference());
    payload.put("amount", command.amountEgp());
    payload.put("inputFields", command.inputFields() != null ? command.inputFields() : Map.of());
    if (properties.getTopupnet().getCallbackUrl() != null) {
      payload.put("callbackUrl", properties.getTopupnet().getCallbackUrl());
    }
    try {
      String body =
          restClient
              .post()
              .uri(url)
              .contentType(MediaType.APPLICATION_JSON)
              .body(payload)
              .retrieve()
              .body(String.class);
      return mapResponse(body, command.paymentReference());
    } catch (HttpClientErrorException ex) {
      return mapErrorBody(ex.getResponseBodyAsString(), ex.getStatusCode().toString());
    } catch (HttpServerErrorException | ResourceAccessException ex) {
      return new BillerOutcome.TimedOut();
    } catch (Exception ex) {
      return new BillerOutcome.TimedOut();
    }
  }

  @Override
  public BillerOutcome queryStatus(BillerStatusQuery query) {
    String url = properties.getTopupnet().getUrl() + "/status/" + query.paymentReference();
    try {
      String body = restClient.get().uri(url).retrieve().body(String.class);
      return mapResponse(body, query.paymentReference());
    } catch (HttpClientErrorException ex) {
      return mapErrorBody(ex.getResponseBodyAsString(), ex.getStatusCode().toString());
    } catch (Exception ex) {
      return new BillerOutcome.TimedOut();
    }
  }

  private BillerOutcome mapResponse(String body, String fallbackRef) throws Exception {
    if (body == null || body.isBlank()) {
      return new BillerOutcome.TimedOut();
    }
    JsonNode json = objectMapper.readTree(body);
    String status = json.path("status").asText("").trim().toUpperCase(Locale.ROOT);
    String ref = extractRef(json, fallbackRef);
    if ("SUCCESS".equals(status) || "PAID".equals(status) || "COMPLETED".equals(status)) {
      return new BillerOutcome.Confirmed(ref);
    }
    if ("ACCEPTED".equals(status) || "PENDING".equals(status)) {
      return new BillerOutcome.Accepted(ref);
    }
    if ("FAILED".equals(status) || "REFUSED".equals(status)) {
      String error = json.path("error").asText("TOPUPNET_REFUSED");
      String message = json.path("message").asText(error);
      return new BillerOutcome.Refused(error, message);
    }
    return new BillerOutcome.TimedOut();
  }

  private BillerOutcome mapErrorBody(String responseBody, String fallbackCode) {
    try {
      if (responseBody != null && !responseBody.isBlank()) {
        JsonNode json = objectMapper.readTree(responseBody);
        String code = json.path("error").asText(fallbackCode);
        String message = json.path("message").asText(code);
        return new BillerOutcome.Refused(code, message);
      }
    } catch (Exception ignored) {
      // Fall back to HTTP code.
    }
    return new BillerOutcome.Refused(fallbackCode, "TopUpNet refused request");
  }

  private static String extractRef(JsonNode json, String fallbackRef) {
    for (String field : new String[] {"externalTxId", "txId", "billerRef", "reference"}) {
      String value = json.path(field).asText("");
      if (!value.isBlank()) {
        return value;
      }
    }
    return fallbackRef;
  }
}
