package com.paylink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Entry point of the PayLink modular monolith. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class PayLinkApplication {

  public static void main(String[] args) {
    SpringApplication.run(PayLinkApplication.class, args);
  }
}
