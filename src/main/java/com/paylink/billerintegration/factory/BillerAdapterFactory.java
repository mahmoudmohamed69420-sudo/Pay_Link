package com.paylink.billerintegration.factory;

import com.paylink.shared.port.BillerPort;
import java.util.List;
import org.springframework.stereotype.Component;

/** Resolves the matching {@link BillerPort} adapter by biller code. */
@Component
public class BillerAdapterFactory {

  public BillerAdapterFactory(List<BillerPort> adapters) {}

  public BillerPort getAdapter(String billerCode) {
    throw new UnsupportedOperationException("Not implemented yet");
  }
}
