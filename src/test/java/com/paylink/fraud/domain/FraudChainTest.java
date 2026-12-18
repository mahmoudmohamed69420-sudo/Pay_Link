package com.paylink.fraud.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.shared.contract.AccountSnapshot;
import com.paylink.shared.contract.AccountStatus;
import com.paylink.shared.contract.FraudCheckRequest;
import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.contract.VerificationLevel;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FraudChainTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final FraudPolicy POLICY =
            new FraudPolicy(
                    new BigDecimal("5.00"),
                    5,
                    Duration.ofSeconds(60),
                    Duration.ofMinutes(10),
                    Duration.ofHours(24));

    private final FraudChain chain =
            FraudChain.of(
                    List.of(
                            new AccountBlockedRule(),
                            new SingleLimitRule(),
                            new DailyTierLimitRule(),
                            new VelocityRule()));

    private static AccountSnapshot account(AccountStatus status, Instant until) {
        return new AccountSnapshot(
                UUID.randomUUID(),
                UserRole.CUSTOMER,
                VerificationLevel.BASIC,
                status,
                until,
                new BigDecimal("5000.00"),
                new BigDecimal("10000.00"));
    }

    private FraudDecision run(
            AccountSnapshot account, String amount, String dailyUsed, int recentAttempts) {
        FraudCheckRequest request =
                new FraudCheckRequest(account.userId(), new BigDecimal(amount), NOW);
        return chain.evaluate(
                new FraudContext(
                        request,
                        account,
                        POLICY,
                        () -> new BigDecimal(dailyUsed),
                        () -> recentAttempts));
    }

    @Test
    void ordinaryPaymentPasses() {
        assertThat(run(account(AccountStatus.ACTIVE, null), "350.00", "0", 0).allowed()).isTrue();
    }

    @Test
    void blockedAccountIsRejectedFirst() {
        FraudDecision d = run(account(AccountStatus.BLOCKED, null), "3.00", "9999", 99);
        assertThat(d.reason()).isEqualTo(FraudRejectionReason.ACCOUNT_BLOCKED);
        assertThat(d.message()).isEqualTo("Account is blocked");
    }

    @Test
    void temporaryBlockMentionsTheEndTimeAndExpires() {
        AccountSnapshot blocked = account(AccountStatus.BLOCKED, NOW.plusSeconds(300));
        assertThat(run(blocked, "50", "0", 0).message()).contains("temporarily blocked");

        AccountSnapshot expired = account(AccountStatus.BLOCKED, NOW.minusSeconds(1));
        assertThat(run(expired, "50", "0", 0).allowed()).isTrue();
    }

    @Test
    void belowMinimumAndAboveSingleLimitAreRejected() {
        AccountSnapshot ok = account(AccountStatus.ACTIVE, null);
        assertThat(run(ok, "4.99", "0", 0).reason()).isEqualTo(FraudRejectionReason.BELOW_MINIMUM);
        assertThat(run(ok, "5.00", "0", 0).allowed()).isTrue();
        assertThat(run(ok, "10000.00", "0", 0).reason())
                .isEqualTo(FraudRejectionReason.DAILY_LIMIT_EXCEEDED); // BASIC daily is 5,000
        assertThat(run(ok, "10000.01", "0", 0).reason())
                .isEqualTo(FraudRejectionReason.ABOVE_SINGLE_LIMIT);
    }

    @Test
    void dailyLimitCountsWhatIsAlreadyUsed() {
        AccountSnapshot ok = account(AccountStatus.ACTIVE, null);
        FraudDecision d = run(ok, "300.00", "4800.00", 0);
        assertThat(d.reason()).isEqualTo(FraudRejectionReason.DAILY_LIMIT_EXCEEDED);
        assertThat(d.message()).contains("5000.00 EGP").contains("4800.00 EGP").contains("300.00 EGP");
        assertThat(run(ok, "200.00", "4800.00", 0).allowed()).isTrue(); // exactly the limit
    }

    @Test
    void sixthAttemptInTheWindowIsRejectedButFifthIsNot() {
        AccountSnapshot ok = account(AccountStatus.ACTIVE, null);
        assertThat(run(ok, "10.00", "0", 4).allowed()).isTrue();
        FraudDecision d = run(ok, "10.00", "0", 5);
        assertThat(d.reason()).isEqualTo(FraudRejectionReason.VELOCITY_EXCEEDED);
    }

    @Test
    void laterRulesAreNotEvaluatedAfterARejection() {
        AtomicInteger dailyCalls = new AtomicInteger();
        AtomicInteger velocityCalls = new AtomicInteger();
        AccountSnapshot ok = account(AccountStatus.ACTIVE, null);
        FraudContext context =
                new FraudContext(
                        new FraudCheckRequest(ok.userId(), new BigDecimal("1.00"), NOW),
                        ok,
                        POLICY,
                        () -> {
                            dailyCalls.incrementAndGet();
                            return BigDecimal.ZERO;
                        },
                        () -> {
                            velocityCalls.incrementAndGet();
                            return 0;
                        });

        assertThat(chain.evaluate(context).reason()).isEqualTo(FraudRejectionReason.BELOW_MINIMUM);
        assertThat(dailyCalls.get()).isEqualTo(0);
        assertThat(velocityCalls.get()).isEqualTo(0);
    }

    @Test
    void emptyChainIsRefused() {
        assertThatThrownBy(() -> FraudChain.of(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
