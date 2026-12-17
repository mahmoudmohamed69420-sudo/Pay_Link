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
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/** TopUpNet async REST/JSON biller adapter. */
@Component
public class TopUpNetAdapter implements BillerPort {

  public static final String BILLER_CODE = "TOPUPNET";

  private final RestClient restClient;
  private final BillerClientProperties properties;
  private final ObjectMapper objectMapper;

  /** Creates a TopUpNet async REST adapter using the configured HTTP client and endpoints. */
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
    Map<String, Object> payload = new HashMap<>();
    payload.put("reference", command.paymentReference());
    payload.put("amount", command.amountEgp());
    payload.put("inputFields", command.inputFields() != null ? command.inputFields() : Map.of());
    if (properties.getTopupnet().getCallbackUrl() != null) {
      payload.put("callbackUrl", properties.getTopupnet().getCallbackUrl());
    }
    String url =
        UriComponentsBuilder.fromUriString(properties.getTopupnet().getUrl())
            .path("/pay")
            .toUriString();
    return JsonBillerSupport.postJson(
        restClient,
        objectMapper,
        url,
        payload,
        "TopUpNet refused request",
        json -> mapResponse(json, command.paymentReference()));
  }

  @Override
  public BillerOutcome queryStatus(BillerStatusQuery query) {
    String url =
        UriComponentsBuilder.fromUriString(properties.getTopupnet().getUrl())
            .path("/status/{reference}")
            .buildAndExpand(query.paymentReference())
            .toUriString();
    return JsonBillerSupport.getJson(
        restClient,
        objectMapper,
        url,
        "TopUpNet refused request",
        json -> mapResponse(json, query.paymentReference()));
  }

  private static BillerOutcome mapResponse(JsonNode json, String fallbackRef) {
    String status = json.path("status").asText("").trim().toUpperCase(Locale.ROOT);
    String ref =
        JsonBillerSupport.firstNonBlankText(
            json, fallbackRef, "externalTxId", "txId", "billerRef", "reference");
    if ("SUCCESS".equals(status) || "PAID".equals(status) || "COMPLETED".equals(status)) {
      return new BillerOutcome.Confirmed(ref);
    }
    if ("ACCEPTED".equals(status) || "PENDING".equals(status)) {
      return new BillerOutcome.Accepted(ref);
    }
    if ("FAILED".equals(status) || "REFUSED".equals(status)) {
      String error = JsonBillerSupport.firstNonBlankText(json, "TOPUPNET_REFUSED", "error", "code");
      String message = JsonBillerSupport.firstNonBlankText(json, error, "message", "reason");
      return new BillerOutcome.Refused(error, message);
    }
    return new BillerOutcome.TimedOut();
  }
}
