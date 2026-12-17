package com.paylink.wallet.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.shared.contract.UserRole;
import com.paylink.testsupport.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CustomerApiIT extends IntegrationTest {

    private static String body(String phone, String password) {
        return "{\"phoneNumber\":\"" + phone + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void registrationCreatesABasicActiveCustomerWithAnEmptyWallet() throws Exception {
        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body(newPhone(), "Passw0rd!")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.verificationLevel").value("BASIC"))
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.dailyLimit").value(5000.00))
                .andExpect(jsonPath("$.walletId").isNotEmpty())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void samePhoneInAnotherSpellingIsADuplicate() throws Exception {
        String phone = newPhone(); // 01010000xxx
        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body(phone, "Passw0rd!")))
                .andExpect(status().isCreated());

        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body("+20" + phone.substring(1), "Passw0rd!")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PHONE_ALREADY_REGISTERED"));
    }

    @Test
    void invalidInputGivesFieldLevelErrors() throws Exception {
        mvc.perform(
                        post("/api/v1/customers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body("12345", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void aCustomerSeesThemselvesButNotOthers() throws Exception {
        UUID me = newCustomer();
        UUID other = newCustomer();
        UUID support = newStaff(UserRole.SUPPORT);

        mvc.perform(as(me, get("/api/v1/customers/" + me))).andExpect(status().isOk());
        mvc.perform(as(me, get("/api/v1/customers/" + other))).andExpect(status().isForbidden());
        mvc.perform(as(support, get("/api/v1/customers/" + other))).andExpect(status().isOk());
    }

    @Test
    void callsWithoutAValidCallerAreRejected() throws Exception {
        UUID me = newCustomer();
        mvc.perform(get("/api/v1/customers/" + me)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/customers/" + me).header("X-User-Id", "not-a-uuid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/customers/" + me).header("X-User-Id", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void supportUpgradesACustomerAndTheDailyLimitRises() throws Exception {
        UUID customer = newCustomer();
        UUID support = newStaff(UserRole.SUPPORT);
        String upgrade = "{\"targetLevel\":\"VERIFIED\",\"reason\":\"KYC documents approved\"}";

        mvc.perform(
                        as(
                                support,
                                put("/api/v1/customers/" + customer + "/verification")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(upgrade)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationLevel").value("VERIFIED"))
                .andExpect(jsonPath("$.dailyLimit").value(30000.00));

        assertThat(audit.forEntity(customer).get(0).reason()).isEqualTo("KYC documents approved");
        assertThat(audit.forEntity(customer).get(0).actorId()).isEqualTo(support);

        mvc.perform(
                        as(
                                support,
                                put("/api/v1/customers/" + customer + "/verification")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(upgrade)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_VERIFIED"));
    }

    @Test
    void aCustomerCannotUpgradeThemselves() throws Exception {
        UUID customer = newCustomer();
        mvc.perform(
                        as(
                                customer,
                                put("/api/v1/customers/" + customer + "/verification")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"targetLevel\":\"VERIFIED\",\"reason\":\"pls\"}")))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAnAdminCreatesAgentsAndEditsLimits() throws Exception {
        UUID admin = newStaff(UserRole.ADMIN);
        UUID customer = newCustomer();

        mvc.perform(
                        as(
                                customer,
                                post("/api/v1/admin/agents")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body(newPhone(), "Passw0rd!"))))
                .andExpect(status().isForbidden());
        mvc.perform(
                        as(
                                admin,
                                post("/api/v1/admin/agents")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body(newPhone(), "Passw0rd!"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("AGENT"));

        mvc.perform(as(admin, get("/api/v1/admin/limits")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void limitChangesNeedAReasonAreAuditedAndTakeEffectImmediately() throws Exception {
        UUID admin = newStaff(UserRole.ADMIN);
        mvc.perform(
                        as(
                                admin,
                                put("/api/v1/admin/limits/VERIFIED")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"singlePaymentLimit\":10000,"
                                                        + "\"dailyPaymentLimit\":40000}")))
                .andExpect(status().isBadRequest());

        mvc.perform(
                        as(
                                admin,
                                put("/api/v1/admin/limits/VERIFIED")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"singlePaymentLimit\":10000,"
                                                        + "\"dailyPaymentLimit\":40000,"
                                                        + "\"reason\":\"Q1 policy\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyPaymentLimit").value(40000.00));
        assertThat(audit.withAction("LIMIT_UPDATED")).isNotEmpty();

        // put it back so other tests see the seeded value
        mvc.perform(
                        as(
                                admin,
                                put("/api/v1/admin/limits/VERIFIED")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"singlePaymentLimit\":10000,"
                                                        + "\"dailyPaymentLimit\":30000,"
                                                        + "\"reason\":\"revert\"}")))
                .andExpect(status().isOk());
    }
}
