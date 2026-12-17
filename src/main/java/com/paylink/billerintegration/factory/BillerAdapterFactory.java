package com.paylink.billerintegration.factory;

import com.paylink.shared.port.BillerPort;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Resolves the matching {@link BillerPort} adapter by biller code. */
@Component
public class BillerAdapterFactory {

  private final Map<String, BillerPort> adaptersByCode;

  /** Registers all biller adapters and fails fast on blank or duplicate normalized codes. */
  public BillerAdapterFactory(List<BillerPort> adapters) {
    Map<String, BillerPort> index = new HashMap<>();
    if (adapters != null) {
      for (BillerPort adapter : adapters) {
        String normalized = normalizeOrThrow(adapter.billerCode());
        BillerPort existing = index.putIfAbsent(normalized, adapter);
        if (existing != null) {
          throw new IllegalStateException("Duplicate biller adapter for code: " + normalized);
        }
      }
    }
    this.adaptersByCode = Map.copyOf(index);
  }

  /** Looks up an adapter by normalized biller code (case-insensitive, trimmed). */
  public BillerPort getAdapter(String billerCode) {
    String normalized = normalizeOrThrow(billerCode);
    BillerPort adapter = adaptersByCode.get(normalized);
    if (adapter == null) {
      throw new IllegalArgumentException("Unknown biller code: " + billerCode);
    }
    return adapter;
  }

  private static String normalizeOrThrow(String code) {
    if (code == null || code.isBlank()) {
      throw new IllegalArgumentException("Biller code must not be blank");
    }
    return code.trim().toUpperCase(Locale.ROOT);
  }
}
