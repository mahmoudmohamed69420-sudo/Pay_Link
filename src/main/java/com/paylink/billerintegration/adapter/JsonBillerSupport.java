package com.paylink.billerintegration.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.shared.contract.BillerOutcome;
import java.util.function.Function;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** Package-private helper centralizing JSON HTTP calls and error/timeout mapping for adapters. */
final class JsonBillerSupport {

  private JsonBillerSupport() {}

  static BillerOutcome postJson(
      RestClient restClient,
      ObjectMapper objectMapper,
      String url,
      Object payload,
      String defaultRefusalMessage,
      Function<JsonNode, BillerOutcome> responseMapper) {
    return execute(
        objectMapper,
        () ->
            restClient
                .post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class),
        defaultRefusalMessage,
        responseMapper);
  }

  static BillerOutcome getJson(
      RestClient restClient,
      ObjectMapper objectMapper,
      String url,
      String defaultRefusalMessage,
      Function<JsonNode, BillerOutcome> responseMapper) {
    return execute(
        objectMapper,
        () -> restClient.get().uri(url).retrieve().body(String.class),
        defaultRefusalMessage,
        responseMapper);
  }

  static String firstNonBlankText(JsonNode json, String fallback, String... fields) {
    for (String field : fields) {
      JsonNode node = json.path(field);
      if (!node.isMissingNode() && !node.isNull()) {
        String value = node.asText("");
        if (!value.isBlank()) {
          return value.trim();
        }
      }
    }
    return fallback;
  }

  private static BillerOutcome execute(
      ObjectMapper objectMapper,
      SupplierWithException<String> call,
      String defaultRefusalMessage,
      Function<JsonNode, BillerOutcome> responseMapper) {
    try {
      String body = call.get();
      if (body == null || body.isBlank()) {
        return new BillerOutcome.TimedOut();
      }
      JsonNode json = objectMapper.readTree(body);
      return responseMapper.apply(json);
    } catch (HttpClientErrorException ex) {
      return parseErrorBody(
          objectMapper,
          ex.getResponseBodyAsString(),
          ex.getStatusCode().toString(),
          defaultRefusalMessage);
    } catch (HttpServerErrorException | ResourceAccessException ex) {
      return new BillerOutcome.TimedOut();
    } catch (Exception ex) {
      return new BillerOutcome.TimedOut();
    }
  }

  private static BillerOutcome parseErrorBody(
      ObjectMapper objectMapper,
      String responseBody,
      String fallbackCode,
      String defaultRefusalMessage) {
    try {
      if (responseBody != null && !responseBody.isBlank()) {
        JsonNode json = objectMapper.readTree(responseBody);
        String code = firstNonBlankText(json, fallbackCode, "error", "code");
        String message = firstNonBlankText(json, code, "message", "reason");
        return new BillerOutcome.Refused(code, message);
      }
    } catch (Exception ignored) {
      // Fall back to HTTP status code when error body is not JSON.
    }
    return new BillerOutcome.Refused(fallbackCode, defaultRefusalMessage);
  }

  @FunctionalInterface
  interface SupplierWithException<T> {
    T get() throws Exception;
  }
}
