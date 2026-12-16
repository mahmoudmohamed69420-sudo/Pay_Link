package com.paylink.notification.repository;

import com.paylink.notification.domain.NotificationLogEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLogEntity, UUID> {

    List<NotificationLogEntity> findByPaymentId(UUID paymentId);
}
