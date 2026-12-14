package com.paylink.notification.service;

import org.springframework.stereotype.Component;

@Component
public class MockPushGateway implements NotificationGateway {
    @Override
    public String getChannel() { return "PUSH"; }

    @Override
    public void send(String recipient, String message) {
        System.out.println("[MOCK PUSH] To: " + recipient + " | Msg: " + message);
    }
}
