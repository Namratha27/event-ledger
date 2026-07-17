package com.charlesschwab.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(AccountService.class)
class AccountServiceTest {
    @Autowired
    private AccountService service;

    @Test
    void computesBalanceRegardlessOfArrivalOrderAndKeepsChronologicalHistory() {
        service.apply("acct-1", request("evt-2", TransactionType.DEBIT, "40.00", "2026-05-15T14:05:00Z"));
        service.apply("acct-1", request("evt-1", TransactionType.CREDIT, "150.00", "2026-05-15T14:02:00Z"));

        AccountDetails details = service.details("acct-1");

        assertThat(details.getBalance()).isEqualByComparingTo("110.00");
        assertThat(details.getRecentTransactions()).extracting(TransactionResponse::getEventId)
                .containsExactly("evt-1", "evt-2");
    }

    @Test
    void duplicateTransactionDoesNotChangeBalance() {
        TransactionRequest request = request("evt-duplicate", TransactionType.CREDIT, "25.00", "2026-05-15T14:02:00Z");

        service.apply("acct-1", request);
        service.apply("acct-1", request);

        assertThat(service.balance("acct-1").getBalance()).isEqualByComparingTo("25.00");
    }

    private TransactionRequest request(String eventId, TransactionType type, String amount, String timestamp) {
        TransactionRequest request = new TransactionRequest();
        request.setEventId(eventId);
        request.setType(type);
        request.setAmount(new BigDecimal(amount));
        request.setCurrency("USD");
        request.setEventTimestamp(Instant.parse(timestamp));
        return request;
    }
}
