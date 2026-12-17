package com.paylink.billerintegration.config;

import com.paylink.billerintegration.callback.TopUpNetCallbackHandler;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Spring wiring for biller integration HTTP clients and fallback callback handling. */
@Configuration
@EnableConfigurationProperties(BillerClientProperties.class)
public class BillerIntegrationConfig {

  private static final Logger log = LoggerFactory.getLogger(BillerIntegrationConfig.class);

  /** Builds a RestClient with strict 10s connect and read timeouts by default. */
  @Bean
  public RestClient billerRestClient(BillerClientProperties properties) {
    Duration timeout = properties.getTimeout();
    HttpClient httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(timeout);
    return RestClient.builder().requestFactory(requestFactory).build();
  }

  /** Fallback no-op callback handler when payment orchestration module is not yet wired. */
  @Bean
  @ConditionalOnMissingBean(TopUpNetCallbackHandler.class)
  public TopUpNetCallbackHandler defaultTopUpNetCallbackHandler() {
    return event ->
        log.info(
            "Received TopUpNet callback externalTxId={} paymentRef={} outcome={}",
            event.externalTxId(),
            event.paymentReference(),
            event.outcome().getClass().getSimpleName());
  }
}
