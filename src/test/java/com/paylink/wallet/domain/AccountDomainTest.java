package com.paylink.wallet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.shared.contract.AccountStatus;
import com.paylink.shared.contract.TopUpMethod;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.contract.VerificationLevel;
import com.paylink.shared.error.ConflictException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private static UserAccount customer() {
        return UserAccount.register("+201012345678", null, "hash", UserRole.CUSTOMER, NOW);
    }

    @Test
    void newAccountIsBasicAndActive() {
        UserAccount user = customer();
        assertThat(user.getVerificationLevel()).isEqualTo(VerificationLevel.BASIC);
        assertThat(user.effectiveStatus(NOW)).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void upgradeWorksOnceAndNotWhileBlocked() {
        UserAccount user = customer();
        user.upgradeToVerified(NOW);
        assertThat(user.getVerificationLevel()).isEqualTo(VerificationLevel.VERIFIED);
        assertThatThrownBy(() -> user.upgradeToVerified(NOW)).isInstanceOf(ConflictException.class);

        UserAccount blocked = customer();
        blocked.block(null, NOW);
        assertThatThrownBy(() -> blocked.upgradeToVerified(NOW))
                .hasMessageContaining("blocked");
    }

    @Test
    void temporaryBlockExpiresByItself() {
        UserAccount user = customer();
        user.block(NOW.plusSeconds(600), NOW);

        assertThat(user.isBlockedAt(NOW.plusSeconds(599))).isTrue();
        assertThat(user.isBlockedAt(NOW.plusSeconds(600))).isFalse();
        assertThat(user.effectiveStatus(NOW.plusSeconds(601))).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void manualBlockCannotBeRepeatedButCanReplaceATemporaryOne() {
        UserAccount user = customer();
        user.block(NOW.plusSeconds(600), NOW);
        user.block(null, NOW); // support turns the velocity block into a manual one
        assertThatThrownBy(() -> user.block(null, NOW))
                .hasMessageContaining("already blocked");
    }

    @Test
    void unblockClearsTheBlockAndFailsWhenNotBlocked() {
        UserAccount user = customer();
        assertThatThrownBy(() -> user.unblock(NOW)).hasMessageContaining("not blocked");
        user.block(null, NOW);
        user.unblock(NOW);
        assertThat(user.isBlockedAt(NOW)).isFalse();
        assertThat(user.getBlockedUntil()).isNull();
    }

    @Test
    void onlyCustomersAndAgentsCanBeBlocked() {
        UserAccount admin = UserAccount.register("PAYLINK", null, "!", UserRole.ADMIN, NOW);
        assertThatThrownBy(() -> admin.block(null, NOW)).hasMessageContaining("Only customer");
    }

    @Test
    void agentIdIsOnlyKeptForCashTopUps() {
        UUID agent = UUID.randomUUID();
        TopUp cash =
                TopUp.completed(
                        UUID.randomUUID(), TopUpMethod.AGENT_CASH, agent, new BigDecimal("50"), NOW);
        TopUp card =
                TopUp.completed(
                        UUID.randomUUID(),
                        TopUpMethod.SIMULATED_CARD,
                        agent,
                        new BigDecimal("50"),
                        NOW);
        assertThat(cash.getAgentId()).isEqualTo(agent);
        assertThat(card.getAgentId()).isNull();
    }

    @Test
    void blockHistoryRecordsHowABlockEnded() {
        UUID user = UUID.randomUUID();
        UUID actor = UUID.randomUUID();
        AccountBlockHistory history = AccountBlockHistory.opened(user, actor, "fraud", NOW, null);
        history.close(actor, "cleared", NOW.plusSeconds(60));
        assertThat(history.getUnblockReason()).isEqualTo("cleared");
        assertThat(history.getUnblockedAt()).isEqualTo(NOW.plusSeconds(60));
    }

    @Test
    void phoneNumbersAreNormalisedToOneSpelling() {
        assertThat(PhoneNumber.normalise("01012345678")).isEqualTo("+201012345678");
        assertThat(PhoneNumber.normalise("+201012345678")).isEqualTo("+201012345678");
        assertThat(PhoneNumber.normalise("1012345678")).isEqualTo("+201012345678");
        assertThatThrownBy(() -> PhoneNumber.normalise("0212345678"))
                .hasMessageContaining("Invalid");
    }

    @Test
    void moneyRoundsOnlyForDisplay() {
        assertThat(Money.forApi(new BigDecimal("0.7500"))).isEqualTo(new BigDecimal("0.75"));
        assertThat(Money.positive(new BigDecimal("2.5")).scale()).isEqualTo(4);
        assertThat(Money.nonNegative(BigDecimal.ZERO).signum()).isEqualTo(0);
        assertThatThrownBy(() -> Money.nonNegative(new BigDecimal("-1")))
                .hasMessageContaining("negative");
    }
}
