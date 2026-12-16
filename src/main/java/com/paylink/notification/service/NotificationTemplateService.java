package com.paylink.notification.service;

import com.paylink.shared.contract.PaymentOutcomeEvent;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

@Service
public class NotificationTemplateService {

    public String buildMessage(PaymentOutcomeEvent event) {
        String state = event.finalState().name().toUpperCase();
        String amountStr = event.totalAmount().setScale(2, RoundingMode.HALF_UP).toPlainString();

        if ("COMPLETED".equals(state)) {
            return String.format(
                    "PayLink: Payment %s to %s for %s EGP succeeded.",
                    event.paymentReference(), event.billerCode(), amountStr);
        }

        String reasonText = event.reason() != null && !event.reason().isBlank()
                ? event.reason()
                : "Biller declined transaction";

        return String.format(
                "PayLink: Payment %s to %s for %s EGP failed (%s). Funds have been released.",
                event.paymentReference(), event.billerCode(), amountStr, reasonText);
    }
}
