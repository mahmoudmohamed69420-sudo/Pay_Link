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
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/** ElectroCo REST/JSON biller adapter. */
@Component
public class ElectroCoAdapter implements BillerPort {

  public static final String BILLER_CODE = "ELECTROCO";

  private final RestClient restClient;
  private final BillerClientProperties properties;
  private final ObjectMapper objectMapper;

  /** Creates an ElectroCo REST adapter using the configured HTTP client and endpoints. */
  public ElectroCoAdapter(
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
    String meter = extractMeterNumber(command != null ? command.inputFields() : null);
    String url =
        UriComponentsBuilder.fromUriString(properties.getElectroco().getUrl())
            .path("/inquiry")
            .queryParam("meter", meter)
            .toUriString();
    try {
      String body = restClient.get().uri(url).retrieve().body(String.class);
      JsonNode json = objectMapper.readTree(body);
      JsonNode amountNode = json.path("amount");
      if (amountNode.isMissingNode() || amountNode.isNull()) {
        return new BillInquiryResult(false, null, null, "Missing amount in ElectroCo response");
      }
      BigDecimal amountDue = new BigDecimal(amountNode.asText());
      String billerRef = JsonBillerSupport.firstNonBlankText(json, meter, "meterNumber");
      return new BillInquiryResult(true, amountDue, billerRef, null);
    } catch (Exception ex) {
      return new BillInquiryResult(
          false, null, null, "ElectroCo inquiry failed: " + ex.getMessage());
    }
  }

  @Override
  public BillerOutcome pay(BillerPayCommand command) {
    String url =
        UriComponentsBuilder.fromUriString(properties.getElectroco().getUrl())
            .path("/pay")
            .toUriString();
    Map<String, Object> requestBody =
        Map.of(
            "reference", command.paymentReference(),
            "amount", command.amountEgp(),
            "inputFields", command.inputFields() != null ? command.inputFields() : Map.of());
    return JsonBillerSupport.postJson(
        restClient,
        objectMapper,
        url,
        requestBody,
        "ElectroCo refused payment",
        json -> mapResponse(json, command.paymentReference()));
  }

  @Override
  public BillerOutcome queryStatus(BillerStatusQuery query) {
    String url =
        UriComponentsBuilder.fromUriString(properties.getElectroco().getUrl())
            .path("/status/{reference}")
            .buildAndExpand(query.paymentReference())
            .toUriString();
    return JsonBillerSupport.getJson(
        restClient,
        objectMapper,
        url,
        "ElectroCo refused payment",
        json -> mapResponse(json, query.paymentReference()));
  }

  private static BillerOutcome mapResponse(JsonNode json, String fallbackRef) {
    String status = json.path("status").asText("").trim().toUpperCase(Locale.ROOT);
    if ("PAID".equals(status) || "SUCCESS".equals(status) || "COMPLETED".equals(status)) {
      String ref = JsonBillerSupport.firstNonBlankText(json, fallbackRef, "billerRef");
      return new BillerOutcome.Confirmed(ref);
    }
    if ("FAILED".equals(status) || "REFUSED".equals(status)) {
      String errorCode =
          JsonBillerSupport.firstNonBlankText(json, "BILLER_REFUSED", "error", "code");
      String message = JsonBillerSupport.firstNonBlankText(json, errorCode, "message", "reason");
      return new BillerOutcome.Refused(errorCode, message);
    }
    return new BillerOutcome.TimedOut();
  }

  private static String extractMeterNumber(Map<String, String> inputFields) {
    if (inputFields == null || inputFields.isEmpty()) {
      return "";
    }
    for (String key : new String[] {"meterNumber", "meter_number", "meter"}) {
      if (inputFields.containsKey(key)) {
        return inputFields.get(key);
      }
    }
    return inputFields.values().iterator().next();
  }
}
