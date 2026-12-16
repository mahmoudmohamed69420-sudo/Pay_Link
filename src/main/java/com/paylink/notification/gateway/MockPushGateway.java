package com.paylink.notification.gateway;

import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class MockPushGateway implements NotificationGateway {

    @Override
    public String channel() {
        return "PUSH";
    }

    @Override
    public void send(UUID customerId, String message) {
        System.out.println("[MOCK PUSH] Customer=" + customerId + " | " + message);
    }
}
