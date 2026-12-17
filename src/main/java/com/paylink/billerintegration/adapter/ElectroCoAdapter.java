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
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/** ElectroCo REST/JSON biller adapter. */
@Component
public class ElectroCoAdapter implements BillerPort {

  public static final String BILLER_CODE = "ELECTROCO";

  private final RestClient restClient;
  private final BillerClientProperties properties;
  private final ObjectMapper objectMapper;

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
    String meter = extractMeterNumber(command.inputFields());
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
      String billerRef = json.path("meterNumber").asText(meter);
      return new BillInquiryResult(true, amountDue, billerRef, null);
    } catch (Exception ex) {
      return new BillInquiryResult(
          false, null, null, "ElectroCo inquiry failed: " + ex.getMessage());
    }
  }

  @Override
  public BillerOutcome pay(BillerPayCommand command) {
    String url = properties.getElectroco().getUrl() + "/pay";
    Map<String, Object> requestBody =
        Map.of(
            "reference", command.paymentReference(),
            "amount", command.amountEgp(),
            "inputFields", command.inputFields() != null ? command.inputFields() : Map.of());
    try {
      String body =
          restClient
              .post()
              .uri(url)
              .contentType(MediaType.APPLICATION_JSON)
              .body(requestBody)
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
    String url = properties.getElectroco().getUrl() + "/status/" + query.paymentReference();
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
    if ("PAID".equals(status) || "SUCCESS".equals(status) || "COMPLETED".equals(status)) {
      String ref = json.path("billerRef").asText("");
      if (ref.isBlank()) {
        ref = fallbackRef;
      }
      return new BillerOutcome.Confirmed(ref);
    }
    if ("FAILED".equals(status) || "REFUSED".equals(status)) {
      String errorCode = json.path("error").asText("BILLER_REFUSED");
      String message = json.path("message").asText(errorCode);
      return new BillerOutcome.Refused(errorCode, message);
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
      // Fall through to generic refusal with HTTP code.
    }
    return new BillerOutcome.Refused(fallbackCode, "ElectroCo refused payment");
  }

  private static String extractMeterNumber(Map<String, String> inputFields) {
    if (inputFields == null || inputFields.isEmpty()) {
      return "";
    }
    if (inputFields.containsKey("meterNumber")) {
      return inputFields.get("meterNumber");
    }
    if (inputFields.containsKey("meter_number")) {
      return inputFields.get("meter_number");
    }
    if (inputFields.containsKey("meter")) {
      return inputFields.get("meter");
    }
    return inputFields.values().iterator().next();
  }
}
