package com.paylink.shared.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lightweight health endpoint polled by Docker Compose. */
@RestController
public class HealthController {

  /** Reports application liveness. */
  @GetMapping("/api/v1/health")
  public Map<String, String> health() {
    return Map.of("status", "UP");
  }
}
