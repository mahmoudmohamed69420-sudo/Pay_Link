package com.paylink.notification.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "notification_logs")
public class NotificationLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String recipient;
    private String channel; // "SMS" or "PUSH"
    private String status;  // "SENT" or "FAILED"

    public void setRecipient(String recipient) { this.recipient = recipient; }
    public void setChannel(String channel) { this.channel = channel; }
    public void setStatus(String status) { this.status = status; }
}
