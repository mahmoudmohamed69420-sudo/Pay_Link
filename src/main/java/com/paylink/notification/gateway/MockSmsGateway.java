package com.paylink.notification.gateway;

import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class MockSmsGateway implements NotificationGateway {

    @Override
    public String channel() {
        return "SMS";
    }

    @Override
    public void send(UUID customerId, String message) {
        System.out.println("[MOCK SMS] Customer=" + customerId + " | " + message);
    }
}
