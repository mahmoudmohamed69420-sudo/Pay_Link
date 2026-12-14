package com.paylink.notification.service;

import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class NotificationService {
    private final List<NotificationGateway> gateways;

    public NotificationService(List<NotificationGateway> gateways) {
        this.gateways = gateways;
    }

    public void notifyUser(String recipient, String message) {
        for (NotificationGateway gateway : gateways) {
            try {
                gateway.send(recipient, message);
            } catch (Exception e) {
                // Hard Case #5: Log failure without crashing the payment
                System.err.println("Failed " + gateway.getChannel() + ": " + e.getMessage());
            }
        }
    }
}
