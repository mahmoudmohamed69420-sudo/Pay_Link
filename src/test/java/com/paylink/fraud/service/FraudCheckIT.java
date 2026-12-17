package com.paylink.fraud.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.shared.contract.AccountSnapshot;
import com.paylink.shared.contract.AccountStatus;
import com.paylink.shared.contract.FraudCheckRequest;
import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;
import com.paylink.shared.contract.HoldRequest;
import com.paylink.shared.contract.ReleaseRequest;
import com.paylink.shared.contract.SystemAccounts;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.port.AccountPort;
import com.paylink.shared.port.FraudCheckPort;
import com.paylink.shared.port.WalletPort;
import com.paylink.testsupport.IntegrationTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class FraudCheckIT extends IntegrationTest {

    @Autowired FraudCheckPort fraud;
    @Autowired WalletPort wallet;
    @Autowired AccountPort accounts;

    private FraudDecision check(UUID customer, String amount, Instant at) {
        return fraud.check(new FraudCheckRequest(customer, new BigDecimal(amount), at));
    }

    @Test
    void singlePaymentBoundsAreEnforced() throws Exception {
        UUID customer = newCustomer();
        Instant now = Instant.now();

        assertThat(check(customer, "4.99", now).reason())
                .isEqualTo(FraudRejectionReason.BELOW_MINIMUM);
        assertThat(check(customer, "10000.01", now).reason())
                .isEqualTo(FraudRejectionReason.ABOVE_SINGLE_LIMIT);
        assertThat(check(customer, "350.00", now).allowed()).isTrue();
    }

    @Test
    void dailyLimitUsesCommittedPaymentsAndForgetsReleasedOnes() throws Exception {
        UUID customer = newCustomer();
        topUp(customer, "5000.00");
        UUID big = UUID.randomUUID();
        wallet.holdFunds(new HoldRequest(big, customer, new BigDecimal("4800.00")));

        FraudDecision rejected = check(customer, "300.00", Instant.now());
        assertThat(rejected.reason()).isEqualTo(FraudRejectionReason.DAILY_LIMIT_EXCEEDED);
        assertThat(rejected.message()).contains("4800.00 EGP");
        assertThat(check(customer, "200.00", Instant.now()).allowed()).isTrue();

        wallet.releaseHold(new ReleaseRequest(big, customer, new BigDecimal("4800.00"), "failed"));
        assertThat(check(customer, "300.00", Instant.now()).allowed()).isTrue();
    }

    @Test
    void sixthPaymentInAMinuteIsRejectedAndTheAccountBlockedForTenMinutes() throws Exception {
        UUID customer = newCustomer();
        Instant t0 = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

        for (int i = 0; i < 5; i++) {
            assertThat(check(customer, "10.00", t0.plusSeconds(i * 9L)).allowed()).isTrue();
        }
        FraudDecision sixth = check(customer, "10.00", t0.plusSeconds(45));

        assertThat(sixth.reason()).isEqualTo(FraudRejectionReason.VELOCITY_EXCEEDED);
        AccountSnapshot account = accounts.find(customer).orElseThrow();
        assertThat(account.accountStatus()).isEqualTo(AccountStatus.BLOCKED);
        assertThat(account.blockedUntil()).isEqualTo(t0.plusSeconds(45).plusSeconds(600));
        assertThat(
                        audit.forEntity(customer).stream()
                                .anyMatch(
                                        r ->
                                                r.action().equals("ACCOUNT_BLOCKED")
                                                        && r.actorId()
                                                                .equals(SystemAccounts.HOUSE_USER_ID)))
                .isTrue();

        FraudDecision seventh = check(customer, "10.00", t0.plusSeconds(50));
        assertThat(seventh.reason()).isEqualTo(FraudRejectionReason.ACCOUNT_BLOCKED);
        assertThat(seventh.message()).contains("temporarily blocked");
    }

    @Test
    void attemptsOutsideTheWindowDoNotCount() throws Exception {
        UUID customer = newCustomer();
        Instant t0 = Instant.now();
        for (int i = 0; i < 5; i++) {
            check(customer, "10.00", t0.plusSeconds(i));
        }
        assertThat(check(customer, "10.00", t0.plusSeconds(120)).allowed()).isTrue();
    }

    @Test
    void supportBlockStopsPaymentsAndUnblockRestoresThem() throws Exception {
        UUID customer = newCustomer();
        UUID support = newStaff(UserRole.SUPPORT);
        mvc.perform(
                        as(
                                support,
                                post("/api/v1/support/accounts/" + customer + "/block")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"reason\":\"chargeback dispute\"}")))
                .andExpect(status().isOk());

        assertThat(check(customer, "50.00", Instant.now()).reason())
                .isEqualTo(FraudRejectionReason.ACCOUNT_BLOCKED);

        mvc.perform(
                        as(
                                support,
                                post("/api/v1/support/accounts/" + customer + "/unblock")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"reason\":\"dispute resolved\"}")))
                .andExpect(status().isOk());
        assertThat(check(customer, "50.00", Instant.now()).allowed()).isTrue();
    }

    @Test
    void unknownCustomerIsAnError() {
        org.junit.jupiter.api.Assertions.assertThrows(
                com.paylink.shared.error.NotFoundException.class,
                () -> check(UUID.randomUUID(), "50.00", Instant.now()));
    }
}
