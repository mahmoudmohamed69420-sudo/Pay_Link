package com.paylink.shared.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link BuildInfoController}. */
class BuildInfoControllerTest {

  @Test
  void returnsExpectedBuildInfo() {
    BuildInfoController controller = new BuildInfoController();

    Map<String, String> response = controller.getBuildInfo();

    assertEquals("paylink", response.get("service"));
    assertEquals("1.0.2", response.get("version"));
  }
}
