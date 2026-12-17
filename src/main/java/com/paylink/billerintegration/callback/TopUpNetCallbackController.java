package com.paylink.billerintegration.callback;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.shared.contract.ApiError;
import com.paylink.shared.contract.BillerOutcome;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP webhook endpoint receiving asynchronous callbacks from TopUpNet. */
@RestController
@RequestMapping("/api/v1/callbacks/topupnet")
public class TopUpNetCallbackController {

  private final TopUpNetCallbackHandler handler;
  private final ObjectMapper objectMapper;

  public TopUpNetCallbackController(TopUpNetCallbackHandler handler, ObjectMapper objectMapper) {
    this.handler = handler;
    this.objectMapper = objectMapper;
  }

  /** Parses native TopUpNet callback JSON and forwards a canonical event downstream. */
  @PostMapping
  public ResponseEntity<Void> receiveCallback(@RequestBody(required = false) String rawPayload) {
    if (rawPayload == null || rawPayload.isBlank()) {
      throw new InvalidCallbackPayloadException("Callback payload must not be empty");
    }
    JsonNode json;
    try {
      json = objectMapper.readTree(rawPayload);
    } catch (Exception ex) {
      throw new InvalidCallbackPayloadException("Malformed JSON callback payload");
    }
    if (json == null || !json.isObject()) {
      throw new InvalidCallbackPayloadException("Callback payload must be a JSON object");
    }

    String reference = textField(json, "reference");
    String rawStatus = textField(json, "status");
    if (reference == null || rawStatus == null) {
      throw new InvalidCallbackPayloadException("Missing required field: reference or status");
    }

    String externalTxId = firstNonBlank(json, "externalTxId", "txId", "transactionId", "billerRef");
    if (externalTxId == null) {
      externalTxId = reference;
    }

    BillerOutcome outcome = mapOutcome(rawStatus, externalTxId, json);
    handler.handle(new TopUpNetCallbackEvent(externalTxId, reference, outcome, rawPayload));
    return ResponseEntity.ok().build();
  }

  /** Maps malformed/invalid callback payloads to HTTP 400 ApiError. */
  @ExceptionHandler(InvalidCallbackPayloadException.class)
  public ResponseEntity<ApiError> handleInvalidPayload(InvalidCallbackPayloadException ex) {
    return ResponseEntity.badRequest()
        .body(new ApiError("INVALID_CALLBACK_PAYLOAD", ex.getMessage(), Instant.now(), List.of()));
  }

  private static BillerOutcome mapOutcome(String rawStatus, String externalTxId, JsonNode json) {
    String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
    if ("SUCCESS".equals(normalized)
        || "PAID".equals(normalized)
        || "COMPLETED".equals(normalized)) {
      return new BillerOutcome.Confirmed(externalTxId);
    }
    if ("FAILED".equals(normalized) || "REFUSED".equals(normalized)) {
      String reasonCode = firstNonBlank(json, "error", "reasonCode");
      if (reasonCode == null) {
        reasonCode = "CALLBACK_FAILED";
      }
      String reasonMessage = firstNonBlank(json, "reason", "message");
      if (reasonMessage == null) {
        reasonMessage = reasonCode;
      }
      return new BillerOutcome.Refused(reasonCode, reasonMessage);
    }
    throw new InvalidCallbackPayloadException("Unsupported callback status: " + rawStatus);
  }

  private static String textField(JsonNode json, String fieldName) {
    JsonNode node = json.get(fieldName);
    if (node == null || node.isNull() || !node.isValueNode()) {
      return null;
    }
    String text = node.asText();
    return text.isBlank() ? null : text.trim();
  }

  private static String firstNonBlank(JsonNode json, String... fields) {
    for (String field : fields) {
      String value = textField(json, field);
      if (value != null) {
        return value;
      }
    }
    return null;
  }

  private static final class InvalidCallbackPayloadException extends RuntimeException {
    InvalidCallbackPayloadException(String message) {
      super(message);
    }
  }
}
