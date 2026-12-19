package com.paylink.shared.api;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes basic build metadata for pipeline deployment verification. */
@RestController
public class BuildInfoController {

  private static final String BUILD_VERSION = "1.0.1";

  /**
   * Returns the current service build metadata.
   *
   * @return map containing the service name and build version
   */
  @GetMapping("/api/v1/build-info")
  public Map<String, String> getBuildInfo() {
    return Map.of("service", "paylink", "version", BUILD_VERSION);
  }
}
