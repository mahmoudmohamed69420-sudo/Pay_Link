package com.paylink;

import com.paylink.audit.AuditService;
import com.paylink.notification.service.MockPushGateway;
import com.paylink.notification.service.MockSmsGateway;
import com.paylink.notification.service.NotificationService;
import com.paylink.pricing.service.PricingService;
import com.paylink.pricing.strategy.FixedFeeStrategy;
import com.paylink.pricing.strategy.PercentageFeeStrategy;
import com.paylink.pricing.strategy.TieredFeeStrategy;
import com.paylink.reconciliation.service.ReconciliationService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
//Test for Biller Catalog & Inquiries, Core Payment Processing (Fees & Configuration), Notifications and Audit & Reconciliation
class ModulesTest {

    @Test
    void testPricingCalculations() {
        PricingService pricingService = new PricingService(Map.of(
                "FIXED", new FixedFeeStrategy(),
                "PERCENTAGE", new PercentageFeeStrategy(),
                "TIERED", new TieredFeeStrategy()
        ));

        // 5% of 200 = 10, minus 3 discount = 7
        BigDecimal fee = pricingService.calculateTotalFee(
                BigDecimal.valueOf(200), "PERCENTAGE", BigDecimal.valueOf(5), BigDecimal.valueOf(3)
        );
        assertEquals(0, BigDecimal.valueOf(7).compareTo(fee));

        // Discount bigger than fee should return 0 (never negative)
        BigDecimal zeroFloor = pricingService.calculateTotalFee(
                BigDecimal.valueOf(50), "FIXED", BigDecimal.valueOf(2), BigDecimal.valueOf(10)
        );
        assertEquals(BigDecimal.ZERO, zeroFloor);
    }

    @Test
    void testNotificationDoesNotThrow() {
        NotificationService notificationService = new NotificationService(
                List.of(new MockSmsGateway(), new MockPushGateway())
        );
        assertDoesNotThrow(() -> notificationService.notifyUser("user@paylink.com", "Payment successful"));
    }

    @Test
    void testAuditServiceDoesNotThrow() {
        AuditService auditService = new AuditService();
        assertDoesNotThrow(() -> auditService.record("CREATE_PROMO", "ADMIN"));
    }

    @Test
    void testReconciliationFindsMismatches() {
        ReconciliationService reconService = new ReconciliationService();

        Map<String, BigDecimal> internal = Map.of(
                "TXN-1", BigDecimal.valueOf(100),
                "TXN-2", BigDecimal.valueOf(50)
        );
        Map<String, BigDecimal> bank = Map.of(
                "TXN-1", BigDecimal.valueOf(100), // Matches
                "TXN-2", BigDecimal.valueOf(45),  // Wrong amount
                "TXN-3", BigDecimal.valueOf(75)   // Missing internally
        );

        List<String> discrepancies = reconService.reconcile(internal, bank);
        assertEquals(2, discrepancies.size());
        assertTrue(discrepancies.contains("TXN-2: AMOUNT_MISMATCH"));
        assertTrue(discrepancies.contains("TXN-3: MISSING_INTERNAL"));
    }
}
