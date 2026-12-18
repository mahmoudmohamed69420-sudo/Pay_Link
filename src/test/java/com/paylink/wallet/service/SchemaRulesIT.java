package com.paylink.wallet.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.testsupport.IntegrationTest;
import com.paylink.wallet.repo.LedgerEntryRepository;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Structural rules from NFR-06 and the append-only ledger (FR-5). */
class SchemaRulesIT extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void everyMoneyColumnIsAnExactDecimal() {
        List<String> notDecimal =
                jdbc.queryForList(
                        "select table_name || '.' || column_name from information_schema.columns "
                                + "where lower(column_name) in ('amount','available_balance',"
                                + "'held_balance','single_payment_limit','daily_payment_limit') "
                                + "and lower(table_name) in ('ledger_entries','wallets','topups',"
                                + "'limit_config','fraud_attempts') "
                                + "and lower(data_type) not in ('numeric','decimal')",
                        String.class);
        assertThat(notDecimal).isEmpty();
    }

    @Test
    void theLedgerRepositoryOffersNoUpdateOrDelete() {
        for (Method m : LedgerEntryRepository.class.getMethods()) {
            String name = m.getName().toLowerCase();
            assertThat(name.startsWith("delete") || name.startsWith("remove")).isFalse();
            assertThat(name.startsWith("update")).isFalse();
        }
    }

    @Test
    void theHouseAccountAndItsWalletAreSeeded() {
        Integer count =
                jdbc.queryForObject(
                        "select count(*) from wallets w join users u on u.user_id = w.user_id "
                                + "where u.phone_number = 'PAYLINK-HOUSE'",
                        Integer.class);
        assertThat(count).isEqualTo(1);
    }
}
