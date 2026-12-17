package com.paylink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Entry point of the PayLink modular monolith. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PayLinkApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayLinkApplication.class, args);
    }
}
