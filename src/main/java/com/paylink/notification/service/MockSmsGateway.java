package com.paylink.notification.service;

import org.springframework.stereotype.Component;

@Component
public class MockSmsGateway implements NotificationGateway {
    @Override
    public String getChannel() { return "SMS"; }

    @Override
    public void send(String recipient, String message) {
        System.out.println("[MOCK SMS] To: " + recipient + " | Msg: " + message);
    }
}
