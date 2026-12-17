package com.paylink.wallet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.shared.contract.LedgerBucket;
import com.paylink.shared.contract.LedgerReferenceType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WalletTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private Wallet wallet;

    @BeforeEach
    void setUp() {
        wallet = Wallet.open(UUID.randomUUID(), NOW);
    }

    private static BigDecimal egp(String value) {
        return new BigDecimal(value);
    }

    @Test
    void newWalletIsEmpty() {
        assertThat(wallet.getAvailableBalance()).isEqualByComparingTo("0");
        assertThat(wallet.getHeldBalance()).isEqualByComparingTo("0");
        assertThat(wallet.getCurrency()).isEqualTo("EGP");
    }

    @Test
    void creditRaisesAvailableAndReturnsOneEntry() {
        LedgerEntry entry =
                wallet.credit(LedgerReferenceType.TOPUP, UUID.randomUUID(), egp("500.00"), NOW);

        assertThat(wallet.getAvailableBalance()).isEqualByComparingTo("500");
        assertThat(entry.signedAmount()).isEqualByComparingTo("500");
        assertThat(entry.getBucket()).isEqualTo(LedgerBucket.AVAILABLE);
    }

    @Test
    void holdMovesMoneyFromAvailableToHeld() {
        wallet.credit(LedgerReferenceType.TOPUP, UUID.randomUUID(), egp("500.00"), NOW);

        List<LedgerEntry> entries = wallet.hold(UUID.randomUUID(), egp("352.50"), NOW);

        assertThat(entries).hasSize(2);
        assertThat(wallet.getAvailableBalance()).isEqualByComparingTo("147.50");
        assertThat(wallet.getHeldBalance()).isEqualByComparingTo("352.50");
    }

    @Test
    void holdFailsWithoutChangingTheWalletWhenFundsAreShort() {
        wallet.credit(LedgerReferenceType.TOPUP, UUID.randomUUID(), egp("400.00"), NOW);
        wallet.hold(UUID.randomUUID(), egp("352.50"), NOW);

        assertThatThrownBy(() -> wallet.hold(UUID.randomUUID(), egp("352.50"), NOW))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(wallet.getAvailableBalance()).isEqualByComparingTo("47.50");
        assertThat(wallet.getHeldBalance()).isEqualByComparingTo("352.50");
    }

    @Test
    void releaseGivesHeldMoneyBack() {
        UUID payment = UUID.randomUUID();
        wallet.credit(LedgerReferenceType.TOPUP, UUID.randomUUID(), egp("500.00"), NOW);
        wallet.hold(payment, egp("352.50"), NOW);

        wallet.release(payment, egp("352.50"), NOW);

        assertThat(wallet.getAvailableBalance()).isEqualByComparingTo("500");
        assertThat(wallet.getHeldBalance()).isEqualByComparingTo("0");
    }

    @Test
    void captureRemovesHeldMoneyForGood() {
        UUID payment = UUID.randomUUID();
        wallet.credit(LedgerReferenceType.TOPUP, UUID.randomUUID(), egp("500.00"), NOW);
        wallet.hold(payment, egp("352.50"), NOW);

        LedgerEntry entry = wallet.capture(payment, egp("352.50"), NOW);

        assertThat(entry.getReferenceType()).isEqualTo(LedgerReferenceType.PAYMENT_CAPTURE);
        assertThat(wallet.getAvailableBalance()).isEqualByComparingTo("147.50");
        assertThat(wallet.getHeldBalance()).isEqualByComparingTo("0");
    }

    @Test
    void cannotCaptureOrReleaseMoreThanIsHeld() {
        UUID payment = UUID.randomUUID();
        wallet.credit(LedgerReferenceType.TOPUP, UUID.randomUUID(), egp("500.00"), NOW);
        wallet.hold(payment, egp("100.00"), NOW);

        assertThatThrownBy(() -> wallet.capture(payment, egp("100.01"), NOW))
                .isInstanceOf(InsufficientFundsException.class);
        assertThatThrownBy(() -> wallet.release(payment, egp("100.01"), NOW))
                .isInstanceOf(InsufficientFundsException.class);
        assertThat(wallet.getHeldBalance()).isEqualByComparingTo("100");
    }

    @Test
    void rejectsZeroNegativeAndOverPreciseAmounts() {
        UUID ref = UUID.randomUUID();
        assertThatThrownBy(() -> wallet.credit(LedgerReferenceType.TOPUP, ref, egp("0"), NOW))
                .hasMessageContaining("greater than zero");
        assertThatThrownBy(() -> wallet.credit(LedgerReferenceType.TOPUP, ref, egp("-5"), NOW))
                .hasMessageContaining("greater than zero");
        assertThatThrownBy(() -> wallet.credit(LedgerReferenceType.TOPUP, ref, egp("1.00001"), NOW))
                .hasMessageContaining("decimals");
    }

    /** NFR-06 property test: after any sequence of operations, balances equal the ledger sums. */
    @Test
    void balancesAlwaysEqualTheLedgerAndNeverGoNegative() {
        Random random = new Random(42);
        List<LedgerEntry> ledger = new ArrayList<>();
        Map<UUID, BigDecimal> open = new HashMap<>();

        for (int i = 0; i < 20_000; i++) {
            BigDecimal amount = BigDecimal.valueOf(1 + random.nextInt(50_000), 2);
            int op = random.nextInt(4);
            try {
                if (op == 0) {
                    ledger.add(
                            wallet.credit(
                                    LedgerReferenceType.TOPUP, UUID.randomUUID(), amount, NOW));
                } else if (op == 1) {
                    UUID payment = UUID.randomUUID();
                    ledger.addAll(wallet.hold(payment, amount, NOW));
                    open.put(payment, amount);
                } else if (!open.isEmpty()) {
                    UUID payment = open.keySet().iterator().next();
                    BigDecimal held = open.remove(payment);
                    if (op == 2) {
                        ledger.addAll(wallet.release(payment, held, NOW));
                    } else {
                        ledger.add(wallet.capture(payment, held, NOW));
                    }
                }
            } catch (InsufficientFundsException expected) {
                // a hold that did not fit; the wallet must be unchanged
            }
            assertThat(wallet.getAvailableBalance().signum() >= 0).isTrue();
            assertThat(wallet.getHeldBalance().signum() >= 0).isTrue();
        }

        BigDecimal available = BigDecimal.ZERO;
        BigDecimal held = BigDecimal.ZERO;
        for (LedgerEntry e : ledger) {
            if (e.getBucket() == LedgerBucket.AVAILABLE) {
                available = available.add(e.signedAmount());
            } else {
                held = held.add(e.signedAmount());
            }
        }
        assertThat(wallet.matches(new LedgerBalances(available, held))).isTrue();
        assertThat(wallet.matches(new LedgerBalances(available.add(BigDecimal.ONE), held)))
                .isFalse();
    }
}
