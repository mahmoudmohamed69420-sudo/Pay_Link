package com.paylink.billerintegration.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuration properties for biller HTTP clients and timeouts. */
@ConfigurationProperties(prefix = "biller")
public class BillerClientProperties {

  private Duration timeout = Duration.ofSeconds(10);
  private Endpoint electroco = new Endpoint("http://localhost:8081");
  private Endpoint aquaco = new Endpoint("http://localhost:8082");
  private Endpoint topupnet =
      new Endpoint("http://localhost:8083", "http://localhost:8080/api/v1/callbacks/topupnet");

  public Duration getTimeout() {
    return timeout;
  }

  /** Sets the connect and read timeout; falls back to 10s if null or non-positive. */
  public void setTimeout(Duration timeout) {
    this.timeout =
        (timeout != null && !timeout.isNegative() && !timeout.isZero())
            ? timeout
            : Duration.ofSeconds(10);
  }

  public Endpoint getElectroco() {
    return electroco;
  }

  public void setElectroco(Endpoint electroco) {
    this.electroco = electroco;
  }

  public Endpoint getAquaco() {
    return aquaco;
  }

  public void setAquaco(Endpoint aquaco) {
    this.aquaco = aquaco;
  }

  public Endpoint getTopupnet() {
    return topupnet;
  }

  public void setTopupnet(Endpoint topupnet) {
    this.topupnet = topupnet;
  }

  /** Endpoint configuration for a biller integration. */
  public static class Endpoint {
    private String url;
    private String callbackUrl;

    public Endpoint() {}

    public Endpoint(String url) {
      this.url = url;
    }

    public Endpoint(String url, String callbackUrl) {
      this.url = url;
      this.callbackUrl = callbackUrl;
    }

    public String getUrl() {
      return url;
    }

    public void setUrl(String url) {
      this.url = url;
    }

    public String getCallbackUrl() {
      return callbackUrl;
    }

    public void setCallbackUrl(String callbackUrl) {
      this.callbackUrl = callbackUrl;
    }
  }
}
