package com.paylink.wallet.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.shared.contract.UserRole;
import com.paylink.wallet.service.WalletService;
import com.paylink.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class WalletApiIT extends IntegrationTest {

    @Autowired WalletService walletService;

    private String topUpBody(String method, String amount, String agentId) {
        return "{\"method\":\""
                + method
                + "\",\"amount\":"
                + amount
                + (agentId == null ? "" : ",\"agentId\":\"" + agentId + "\"")
                + "}";
    }

    @Test
    void aNewWalletIsEmpty() throws Exception {
        UUID customer = newCustomer();
        mvc.perform(as(customer, get("/api/v1/wallets/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EGP"))
                .andExpect(jsonPath("$.availableBalance").value(0.00))
                .andExpect(jsonPath("$.heldBalance").value(0.00));
    }

    @Test
    void cardTopUpRaisesTheBalanceAndWritesOneLedgerEntryAndOneAuditRecord() throws Exception {
        UUID customer = newCustomer();

        mvc.perform(
                        as(
                                customer,
                                post("/api/v1/wallets/me/topups")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(topUpBody("SIMULATED_CARD", "500.00", null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.newAvailableBalance").value(500.00));

        mvc.perform(as(customer, get("/api/v1/wallets/me/transactions")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].referenceType").value("TOPUP"))
                .andExpect(jsonPath("$.items[0].direction").value("CREDIT"))
                .andExpect(jsonPath("$.items[0].amount").value(500.00));

        assertThat(walletService.isConsistentWithLedger(customer)).isTrue();
        assertThat(audit.withAction("LEDGER_TOPUP").stream()
                        .filter(r -> r.actorId().equals(customer))
                        .count())
                .isEqualTo(1);
    }

    @Test
    void historyIsNewestFirstAndPaged() throws Exception {
        UUID customer = newCustomer();
        topUp(customer, "10.00");
        topUp(customer, "20.00");
        topUp(customer, "30.00");

        mvc.perform(as(customer, get("/api/v1/wallets/me/transactions?page=0&size=2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.items[0].amount").value(30.00));
        mvc.perform(as(customer, get("/api/v1/wallets/me/transactions?page=1&size=2")))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].amount").value(10.00));
    }

    @Test
    void badTopUpAmountsAreRejected() throws Exception {
        UUID customer = newCustomer();
        for (String amount : new String[] {"0", "-5.00", "10.005"}) {
            mvc.perform(
                            as(
                                    customer,
                                    post("/api/v1/wallets/me/topups")
                                            .contentType(MediaType.APPLICATION_JSON)
                                            .content(topUpBody("SIMULATED_CARD", amount, null))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void cashTopUpNeedsARealAgent() throws Exception {
        UUID admin = newStaff(UserRole.ADMIN);
        UUID customer = newCustomer();
        String agentBody = "{\"phoneNumber\":\"" + newPhone() + "\",\"password\":\"Passw0rd!\"}";
        String created =
                mvc.perform(
                                as(
                                        admin,
                                        post("/api/v1/admin/agents")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(agentBody)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String agentId = json.readTree(created).get("userId").asText();

        mvc.perform(
                        as(
                                customer,
                                post("/api/v1/wallets/me/topups")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(topUpBody("AGENT_CASH", "100.00", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AGENT_REQUIRED"));
        mvc.perform(
                        as(
                                customer,
                                post("/api/v1/wallets/me/topups")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(topUpBody("AGENT_CASH", "100.00", customer.toString()))))
                .andExpect(status().isNotFound());
        mvc.perform(
                        as(
                                customer,
                                post("/api/v1/wallets/me/topups")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(topUpBody("AGENT_CASH", "100.00", agentId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.newAvailableBalance").value(100.00));
    }

    @Test
    void aBlockedAccountCannotTopUp() throws Exception {
        UUID customer = newCustomer();
        UUID support = newStaff(UserRole.SUPPORT);
        mvc.perform(
                        as(
                                support,
                                post("/api/v1/support/accounts/" + customer + "/block")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"reason\":\"suspected fraud\"}")))
                .andExpect(status().isOk());

        mvc.perform(
                        as(
                                customer,
                                post("/api/v1/wallets/me/topups")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(topUpBody("SIMULATED_CARD", "50.00", null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"));
    }

    @Test
    void staffCannotTopUp() throws Exception {
        UUID support = newStaff(UserRole.SUPPORT);
        mvc.perform(
                        as(
                                support,
                                post("/api/v1/wallets/me/topups")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(topUpBody("SIMULATED_CARD", "50.00", null))))
                .andExpect(status().isForbidden());
    }
}
