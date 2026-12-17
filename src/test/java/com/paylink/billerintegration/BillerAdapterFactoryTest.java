package com.paylink.billerintegration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.billerintegration.adapter.AquaCoAdapter;
import com.paylink.billerintegration.adapter.ElectroCoAdapter;
import com.paylink.billerintegration.adapter.TopUpNetAdapter;
import com.paylink.billerintegration.config.BillerClientProperties;
import com.paylink.billerintegration.factory.BillerAdapterFactory;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.BillerOutcome;
import com.paylink.shared.contract.BillerPayCommand;
import com.paylink.shared.contract.BillerStatusQuery;
import com.paylink.shared.port.BillerPort;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class BillerAdapterFactoryTest {

  private final BillerClientProperties properties = new BillerClientProperties();
  private final RestClient restClient = RestClient.create();
  private final ObjectMapper objectMapper = new ObjectMapper();

  private final ElectroCoAdapter electroCo =
      new ElectroCoAdapter(restClient, properties, objectMapper);
  private final AquaCoAdapter aquaCo = new AquaCoAdapter(restClient, properties);
  private final TopUpNetAdapter topUpNet =
      new TopUpNetAdapter(restClient, properties, objectMapper);

  @Test
  void baF01_resolvesElectroCoAdapterByExactBillerCode() {
    BillerAdapterFactory factory = new BillerAdapterFactory(List.of(electroCo, aquaCo, topUpNet));

    BillerPort resolved = factory.getAdapter("ELECTROCO");

    assertSame(electroCo, resolved);
    assertEquals("ELECTROCO", resolved.billerCode());
  }

  @Test
  void baF02_resolvesAquaCoAndTopUpNetAdaptersByExactBillerCode() {
    BillerAdapterFactory factory = new BillerAdapterFactory(List.of(electroCo, aquaCo, topUpNet));

    assertSame(aquaCo, factory.getAdapter("AQUACO"));
    assertSame(topUpNet, factory.getAdapter("TOPUPNET"));
  }

  @Test
  void baF03_normalizesCaseAndWhitespaceOnLookup() {
    BillerAdapterFactory factory = new BillerAdapterFactory(List.of(electroCo, aquaCo, topUpNet));

    assertSame(electroCo, factory.getAdapter("  electroco  "));
    assertSame(aquaCo, factory.getAdapter(" AquaCo\t"));
    assertSame(topUpNet, factory.getAdapter("TopUpNet "));
  }

  @Test
  void baF04_throwsClearExceptionOnUnknownBillerCode() {
    BillerAdapterFactory factory = new BillerAdapterFactory(List.of(electroCo, aquaCo, topUpNet));

    assertThrows(IllegalArgumentException.class, () -> factory.getAdapter("UNKNOWN_BILLER"));
    assertThrows(IllegalArgumentException.class, () -> factory.getAdapter("   "));
    assertThrows(IllegalArgumentException.class, () -> factory.getAdapter(null));
  }

  @Test
  void baF05_failsFastWhenDuplicateNormalizedBillerCodesAreRegistered() {
    BillerPort duplicateElectroCo = stubAdapter(" electroco ");

    assertThrows(
        IllegalStateException.class,
        () -> new BillerAdapterFactory(List.of(electroCo, duplicateElectroCo)));
  }

  private static BillerPort stubAdapter(String code) {
    return new BillerPort() {
      @Override
      public String billerCode() {
        return code;
      }

      @Override
      public BillInquiryResult inquire(BillInquiryCommand command) {
        return null;
      }

      @Override
      public BillerOutcome pay(BillerPayCommand command) {
        return null;
      }

      @Override
      public BillerOutcome queryStatus(BillerStatusQuery query) {
        return null;
      }
    };
  }
}
