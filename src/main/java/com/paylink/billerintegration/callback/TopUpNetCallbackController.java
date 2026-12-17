package com.paylink.billerintegration.callback;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP webhook endpoint receiving asynchronous callbacks from TopUpNet. */
@RestController
@RequestMapping("/api/v1/callbacks/topupnet")
public class TopUpNetCallbackController {

  public TopUpNetCallbackController(TopUpNetCallbackHandler handler, ObjectMapper objectMapper) {}

  @PostMapping
  public ResponseEntity<Void> receiveCallback(@RequestBody String rawPayload) {
    throw new UnsupportedOperationException("Not implemented yet");
  }
}
