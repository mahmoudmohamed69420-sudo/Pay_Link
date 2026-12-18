package com.paylink.payment.application.retry;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Runtime settings for unknown-payment retries. */
@ConfigurationProperties(prefix = "paylink.retry")
public record RetryProperties(
    Duration pollInterval, int batchSize, int maxAttempts, List<Duration> backoff) {
  public RetryProperties {
    if (pollInterval == null || pollInterval.isNegative() || pollInterval.isZero()) {
      throw new IllegalArgumentException("Retry poll interval must be positive");
    }
    if (batchSize < 1 || maxAttempts < 1 || backoff == null || backoff.isEmpty()) {
      throw new IllegalArgumentException("Retry settings must be positive");
    }
    backoff = List.copyOf(backoff);
  }

  public Duration nextDelayAfter(int completedRetries) {
    if (completedRetries < 0 || completedRetries >= backoff.size()) {
      return null;
    }
    return backoff.get(completedRetries);
  }
}
