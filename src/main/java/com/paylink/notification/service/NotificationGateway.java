package com.paylink.notification.service;

public interface NotificationGateway {
    String getChannel();
    void send(String recipient, String message);
}
