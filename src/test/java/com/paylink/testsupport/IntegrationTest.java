package com.paylink.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.shared.contract.UserRole;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.repo.UserRepository;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Base class: full application on an in-memory H2 database in PostgreSQL mode, with the real
 * Flyway migrations. The database is shared by every test class, so each test creates its own
 * users and never relies on an empty table.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestPorts.class)
public abstract class IntegrationTest {

    private static final AtomicInteger PHONE_COUNTER = new AtomicInteger(10_000_000);

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected UserRepository users;
    @Autowired protected RecordingAuditPort audit;
    @Autowired protected StubPaymentLookup paymentLookup;

    protected static String newPhone() {
        return "010" + PHONE_COUNTER.incrementAndGet();
    }

    /** Registers a customer through the real endpoint and returns its id. */
    protected UUID newCustomer() throws Exception {
        String body =
                mvc.perform(
                                post("/api/v1/customers")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"phoneNumber\":\""
                                                        + newPhone()
                                                        + "\",\"password\":\"Passw0rd!\"}"))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return UUID.fromString(json.readTree(body).get("userId").asText());
    }

    /** Support, admin and similar staff have no public sign-up, so insert them directly. */
    protected UUID newStaff(UserRole role) {
        UserAccount staff =
                UserAccount.register(newPhone(), null, "x", role, Instant.now());
        return users.save(staff).getId();
    }

    protected static MockHttpServletRequestBuilder as(UUID user, MockHttpServletRequestBuilder b) {
        return b.header("X-User-Id", user.toString());
    }

    protected void topUp(UUID customer, String amount) throws Exception {
        mvc.perform(
                        as(
                                customer,
                                post("/api/v1/wallets/me/topups")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"method\":\"SIMULATED_CARD\",\"amount\":"
                                                        + amount
                                                        + "}")))
                .andExpect(status().isCreated());
    }

    protected static void assertEq(String expected, java.math.BigDecimal actual) {
        Assertions.assertEquals(
                0,
                new java.math.BigDecimal(expected).compareTo(actual),
                "expected " + expected + " but was " + actual);
    }
}
