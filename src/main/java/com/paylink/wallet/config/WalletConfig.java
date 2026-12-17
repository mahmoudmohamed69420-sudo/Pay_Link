package com.paylink.wallet.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Password hashing. BCrypt cost is configurable so tests can run with a cheap one. */
@Configuration
public class WalletConfig {

    @Bean
    public PasswordEncoder passwordEncoder(
            @Value("${paylink.security.bcrypt-strength:10}") int strength) {
        return new BCryptPasswordEncoder(strength);
    }
}
