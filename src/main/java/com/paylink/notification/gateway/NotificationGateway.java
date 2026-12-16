package com.paylink.notification.gateway;

import java.util.UUID;

public interface NotificationGateway {

    String channel();

    void send(UUID customerId, String message);
}
