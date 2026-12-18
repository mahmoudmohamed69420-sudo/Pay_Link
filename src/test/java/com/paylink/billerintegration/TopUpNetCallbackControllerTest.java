package com.paylink.billerintegration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.billerintegration.callback.TopUpNetCallbackController;
import com.paylink.billerintegration.callback.TopUpNetCallbackEvent;
import com.paylink.billerintegration.callback.TopUpNetCallbackHandler;
import com.paylink.shared.contract.BillerOutcome;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TopUpNetCallbackController.class)
@ContextConfiguration(classes = TopUpNetCallbackController.class)
class TopUpNetCallbackControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private TopUpNetCallbackHandler handler;

  @Test
  void baC01_validSuccessPayloadReturns200AndEmitsConfirmedEvent() throws Exception {
    String payload =
        "{\"externalTxId\":\"TX-9090\",\"reference\":\"PAY-1001\",\"status\":\"success\"}";

    mockMvc
        .perform(
            post("/api/v1/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isOk());

    ArgumentCaptor<TopUpNetCallbackEvent> captor =
        ArgumentCaptor.forClass(TopUpNetCallbackEvent.class);
    verify(handler).handle(captor.capture());

    TopUpNetCallbackEvent event = captor.getValue();
    assertEquals("TX-9090", event.externalTxId());
    assertEquals("PAY-1001", event.paymentReference());
    assertEquals(payload, event.rawPayload());
    BillerOutcome.Confirmed confirmed =
        assertInstanceOf(BillerOutcome.Confirmed.class, event.outcome());
    assertEquals("TX-9090", confirmed.externalRef());
  }

  @Test
  void baC02_validFailurePayloadReturns200AndEmitsRefusedEvent() throws Exception {
    String payload =
        "{\"externalTxId\":\"TX-9091\",\"reference\":\"PAY-1002\","
            + "\"status\":\"failed\",\"reason\":\"PROVIDER_DECLINED\"}";

    mockMvc
        .perform(
            post("/api/v1/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isOk());

    ArgumentCaptor<TopUpNetCallbackEvent> captor =
        ArgumentCaptor.forClass(TopUpNetCallbackEvent.class);
    verify(handler).handle(captor.capture());

    TopUpNetCallbackEvent event = captor.getValue();
    assertEquals("TX-9091", event.externalTxId());
    assertEquals("PAY-1002", event.paymentReference());
    BillerOutcome.Refused refused = assertInstanceOf(BillerOutcome.Refused.class, event.outcome());
    assertEquals("PROVIDER_DECLINED", refused.message());
  }

  @Test
  void baC03_duplicateDeliveryReturns200AndForwardsForIdempotentDeduplication() throws Exception {
    String payload =
        "{\"externalTxId\":\"TX-9090\",\"reference\":\"PAY-1001\",\"status\":\"success\"}";

    mockMvc
        .perform(
            post("/api/v1/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            post("/api/v1/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isOk());

    ArgumentCaptor<TopUpNetCallbackEvent> captor =
        ArgumentCaptor.forClass(TopUpNetCallbackEvent.class);
    verify(handler, times(2)).handle(captor.capture());
    List<TopUpNetCallbackEvent> events = captor.getAllValues();
    assertEquals("TX-9090", events.get(0).externalTxId());
    assertEquals("TX-9090", events.get(1).externalTxId());
  }

  @Test
  void baC04_malformedOrMissingFieldsReturns400AndEmitsNothing() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{malformed-json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").exists())
        .andExpect(jsonPath("$.message").exists());

    mockMvc
        .perform(
            post("/api/v1/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"success\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").exists());

    verifyNoInteractions(handler);
  }
}
