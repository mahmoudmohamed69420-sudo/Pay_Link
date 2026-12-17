package com.paylink.payment.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.payment.application.ForbiddenActorException;
import com.paylink.payment.application.IdempotencyConflictException;
import com.paylink.payment.application.PaymentNotFoundException;
import com.paylink.payment.application.PaymentOrchestrator;
import com.paylink.shared.contract.PageResponse;
import com.paylink.shared.contract.PaymentState;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PaymentController.class)
@ContextConfiguration(
    classes = {
      PaymentController.class,
      PaymentExceptionHandler.class,
      HeaderCurrentActorResolver.class
    })
class PaymentControllerTest {

  private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final UUID SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final UUID INQUIRY_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final Instant CREATED_AT = Instant.parse("2026-12-17T12:00:00Z");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private PaymentOrchestrator orchestrator;

  @Test
  void pc01_postPaymentsWithIdempotencyKeyReturns200AndScale2Decimals() throws Exception {
    when(orchestrator.pay(any(PayBillRequest.class), eq("abc-123"), any(CurrentActor.class)))
        .thenReturn(
            new PaymentResponse(
                "PAY-2026-0001",
                PaymentState.COMPLETED,
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                "Payment completed",
                CREATED_AT));

    String body =
        String.format(
            "{\"serviceId\":\"%s\",\"inquiryId\":\"%s\",\"inputFields\":{\"meterNumber\":\"MTR-100\"}}",
            SERVICE_ID, INQUIRY_ID);

    mockMvc
        .perform(
            post("/api/v1/payments")
                .header("Idempotency-Key", "abc-123")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("PAY-2026-0001"))
        .andExpect(jsonPath("$.status").value("COMPLETED"))
        .andExpect(jsonPath("$.billAmount").value(350.00))
        .andExpect(jsonPath("$.serviceFee").value(2.50))
        .andExpect(jsonPath("$.totalAmount").value(352.50));
  }

  @Test
  void pc02_postPaymentsMissingIdempotencyKeyReturns400ApiError() throws Exception {
    String body =
        String.format(
            "{\"serviceId\":\"%s\",\"inquiryId\":\"%s\",\"inputFields\":{\"meterNumber\":\"MTR-100\"}}",
            SERVICE_ID, INQUIRY_ID);

    mockMvc
        .perform(
            post("/api/v1/payments")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").exists())
        .andExpect(jsonPath("$.message").exists());
  }

  @Test
  void pc03_postPaymentsInvalidBodyReturns400ApiError() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/payments")
                .header("Idempotency-Key", "abc-123")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"inputFields\":{}}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").exists())
        .andExpect(jsonPath("$.fieldErrors").isArray());
  }

  @Test
  void pc04_postPaymentsIdempotencyConflictReturns409ApiError() throws Exception {
    when(orchestrator.pay(any(PayBillRequest.class), eq("abc-123"), any(CurrentActor.class)))
        .thenThrow(
            new IdempotencyConflictException("Idempotency-Key reused with different payload"));

    String body =
        String.format(
            "{\"serviceId\":\"%s\",\"inquiryId\":\"%s\",\"inputFields\":{\"meterNumber\":\"MTR-999\"}}",
            SERVICE_ID, INQUIRY_ID);

    mockMvc
        .perform(
            post("/api/v1/payments")
                .header("Idempotency-Key", "abc-123")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
  }

  @Test
  void pc05_getPaymentByReferenceReturns200WhenFoundAnd404WhenMissing() throws Exception {
    when(orchestrator.getByReference(eq("PAY-1"), any(CurrentActor.class)))
        .thenReturn(
            new PaymentResponse(
                "PAY-1",
                PaymentState.COMPLETED,
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                "Payment completed",
                CREATED_AT));
    when(orchestrator.getByReference(eq("PAY-404"), any(CurrentActor.class)))
        .thenThrow(new PaymentNotFoundException("Payment not found"));

    mockMvc
        .perform(
            get("/api/v1/payments/PAY-1")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reference").value("PAY-1"));

    mockMvc
        .perform(
            get("/api/v1/payments/PAY-404")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PAYMENT_NOT_FOUND"));
  }

  @Test
  void pc06_getPaymentsListReturnsPaginatedPageResponse() throws Exception {
    when(orchestrator.listPayments(eq(0), eq(20), any(CurrentActor.class)))
        .thenReturn(
            new PageResponse<>(
                List.of(
                    new PaymentResponse(
                        "PAY-1",
                        PaymentState.COMPLETED,
                        new BigDecimal("350.00"),
                        new BigDecimal("2.50"),
                        new BigDecimal("352.50"),
                        "Payment completed",
                        CREATED_AT)),
                0,
                20,
                1));

    mockMvc
        .perform(
            get("/api/v1/payments?page=0&size=20")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.totalItems").value(1))
        .andExpect(jsonPath("$.items[0].reference").value("PAY-1"));
  }

  @Test
  void pc07_missingOrInvalidActorHeadersReturn401ApiError() throws Exception {
    mockMvc
        .perform(get("/api/v1/payments"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

    mockMvc
        .perform(
            get("/api/v1/payments")
                .header("X-User-Id", "not-a-uuid")
                .header("X-User-Role", "CUSTOMER"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

    mockMvc
        .perform(
            get("/api/v1/payments")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "SUPERUSER"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }

  @Test
  void pc08_nonAgentAttemptingOnBehalfOfCustomerReturns403ApiError() throws Exception {
    when(orchestrator.pay(any(PayBillRequest.class), eq("abc-403"), any(CurrentActor.class)))
        .thenThrow(
            new ForbiddenActorException("Only AGENT accounts may pay on behalf of a customer"));

    String body =
        String.format(
            "{\"serviceId\":\"%s\",\"inquiryId\":\"%s\",\"inputFields\":{\"meterNumber\":\"MTR-100\"},"
                + "\"onBehalfOfCustomerId\":\"%s\"}",
            SERVICE_ID, INQUIRY_ID, UUID.randomUUID());

    mockMvc
        .perform(
            post("/api/v1/payments")
                .header("Idempotency-Key", "abc-403")
                .header("X-User-Id", USER_ID.toString())
                .header("X-User-Role", "CUSTOMER")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }
}
